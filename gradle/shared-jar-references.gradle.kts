import groovy.json.JsonSlurper
import java.io.File
import java.util.zip.ZipFile
import org.gradle.api.file.FileCollection
import org.gradle.api.tasks.bundling.AbstractArchiveTask
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Handle
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MultiANewArrayInsnNode
import org.objectweb.asm.tree.TypeInsnNode

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.ow2.asm:asm-tree:9.9.1") }
}

/*
 * A cohort jar is compiled against its oldest Minecraft version but installed on every member.
 * Compiling each member separately cannot notice a changed return type, because javac simply
 * emits the new descriptor there. This task links the anchor's real distribution jar against
 * the Minecraft classes each member runs, in the names that jar uses at runtime.
 */
val gameOwners = listOf("net/minecraft/", "com/mojang/blaze3d/", "com/mojang/math/", "com/mojang/realmsclient/",
    "net/neoforged/neoforge/", "net/minecraftforge/")
val objectMethods = setOf("getClass", "hashCode", "equals", "toString", "notify", "notifyAll", "wait", "clone")

fun isGameClass(name: String) = gameOwners.any(name::startsWith)

data class Reference(val owner: String, val name: String = "", val descriptor: String = "") {
    override fun toString() = if (name.isEmpty()) owner else "$owner.$name$descriptor"
}

/** Looks members up through superclasses and interfaces, as the JVM does when it links a call. */
class GameClasses(files: Iterable<File>) : AutoCloseable {
    private val archives = files.map(::ZipFile)
    private val cache = HashMap<String, ClassNode?>()

    fun find(name: String): ClassNode? = cache.getOrPut(name) {
        archives.firstNotNullOfOrNull { archive ->
            archive.getEntry("$name.class")?.let { entry ->
                ClassNode().also { node ->
                    archive.getInputStream(entry).use {
                        ClassReader(it).accept(node, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG)
                    }
                }
            }
        }
    }

    fun resolves(reference: Reference): Boolean {
        val owner = find(reference.owner) ?: return false
        if (reference.name.isEmpty()) return true
        val pending = ArrayDeque(listOf(owner))
        val seen = HashSet<String>()
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (!seen.add(node.name)) continue
            if (node.methods.any { it.name == reference.name && it.desc == reference.descriptor } ||
                node.fields.any { it.name == reference.name && it.desc == reference.descriptor }) return true
            for (parent in listOfNotNull(node.superName) + node.interfaces) {
                if (parent == "java/lang/Object") continue
                // A member inherited from a library class is outside this check.
                pending += find(parent) ?: if (isGameClass(parent)) continue else return true
            }
        }
        return reference.name in objectMethods
    }

    override fun close() = archives.forEach(ZipFile::close)
}

fun annotationValue(annotation: AnnotationNode, key: String): Any? =
    annotation.values.orEmpty().chunked(2).firstOrNull { it[0] == key }?.get(1)

/** Exact `Lowner;name(desc)ret` injection points inside a mixin annotation, at any nesting depth. */
fun injectionTargets(value: Any?, found: MutableSet<Reference>) {
    when (value) {
        is List<*> -> value.forEach { injectionTargets(it, found) }
        is AnnotationNode -> {
            (annotationValue(value, "target") as? String)?.let { target ->
                Regex("L([^;]+);([^(:]+)(?::(.+)|(\\(.*))").matchEntire(target)?.destructured?.let { (owner, name, field, method) ->
                    found += Reference(owner, name, field + method)
                }
            }
            injectionTargets(value.values, found)
        }
    }
}

fun references(node: ClassNode): Set<Reference> {
    val found = LinkedHashSet<Reference>()
    fun type(type: Type) {
        when (type.sort) {
            Type.ARRAY -> type(type.elementType)
            Type.OBJECT -> found += Reference(type.internalName)
            Type.METHOD -> { type(type.returnType); type.argumentTypes.forEach(::type) }
        }
    }
    fun constant(value: Any?) {
        when (value) {
            is Type -> type(value)
            is Handle -> found += Reference(value.owner, value.name, value.desc)
        }
    }
    listOfNotNull(node.superName).plus(node.interfaces).forEach { found += Reference(it) }
    node.fields.forEach { type(Type.getType(it.desc)) }
    val mixinTargets = node.invisibleAnnotations.orEmpty().filter { it.desc.endsWith("/Mixin;") }.flatMap { mixin ->
        (annotationValue(mixin, "value") as? List<*>).orEmpty().map { (it as Type).internalName } +
            (annotationValue(mixin, "targets") as? List<*>).orEmpty().map { it.toString().replace('.', '/') }
    }
    mixinTargets.forEach { found += Reference(it) }
    for (method in node.methods) {
        type(Type.getMethodType(method.desc))
        for (annotation in method.visibleAnnotations.orEmpty()) {
            injectionTargets(annotation, found)
            // Only an exact descriptor names one method; bare names are matched loosely by Mixin.
            (annotationValue(annotation, "method") as? List<*>).orEmpty().map(Any?::toString)
                .filter { it.matches(Regex("[^;]+\\(.*\\).+")) }
                .forEach { hook ->
                    mixinTargets.forEach { found += Reference(it, hook.substringBefore('('), hook.substring(hook.indexOf('('))) }
                }
        }
        for (instruction in method.instructions) {
            when (instruction) {
                is MethodInsnNode -> if (!instruction.owner.startsWith("[")) {
                    found += Reference(instruction.owner, instruction.name, instruction.desc)
                }
                is FieldInsnNode -> found += Reference(instruction.owner, instruction.name, instruction.desc)
                is TypeInsnNode -> type(Type.getObjectType(instruction.desc))
                is MultiANewArrayInsnNode -> type(Type.getType(instruction.desc))
                is LdcInsnNode -> constant(instruction.cst)
                is InvokeDynamicInsnNode -> instruction.bsmArgs.forEach(::constant)
            }
        }
    }
    return found.filterTo(LinkedHashSet()) { isGameClass(it.owner) }
}

/** The Minecraft jars of a node in the names its distribution jar uses. */
fun runtimeGameJars(node: Project): FileCollection {
    val loom = node.extensions.getByName("loom")
    val loader = node.name.substringAfterLast('-')
    val remapped = !node.name.startsWith("26.")
    // Fabric Loom and Architectury Loom are separate plugins, so neither type is importable here.
    val getter = loom.javaClass.methods.first { it.name == "getMinecraftJarsCollection" && it.parameterCount == 1 }
    val namespace = when {
        !remapped -> "NAMED"
        loader == "fabric" -> "INTERMEDIARY"
        else -> "MOJANG"
    }
    val value = getter.parameterTypes.single().enumConstants.first { (it as Enum<*>).name == namespace }
    return getter.invoke(loom, value) as FileCollection
}

val cohortMembers = (extra["compatibility.cohortMembers"] as String).split(',')
val releaseAnchor = extra["compatibility.releaseAnchor"] as Boolean
val cohortLoader = project.name.substringAfterLast('-')

// Each member resolves its own jars; the anchor only reads the resulting list.
tasks.register("prepareSharedJarMember") {
    description = "Lists this node's Minecraft and loader jars for verifySharedJar."
    val list = layout.buildDirectory.file("shared-jar/game-jars.txt")
    outputs.upToDateWhen { false }
    doLast {
        val jars = runtimeGameJars(project).files.toMutableSet()
        // Loom leaves the loader's classes outside the Minecraft jar on unobfuscated targets.
        if (project.name.startsWith("26.") && cohortLoader != "fabric") {
            jars += configurations.getByName("compileClasspath").files.filter { it.extension == "jar" }
        }
        list.get().asFile.apply { parentFile.mkdirs(); writeText(jars.joinToString("\n")) }
    }
}

if (releaseAnchor && cohortMembers.size > 1) {
    val distribution = if (project.name.startsWith("26.")) "jar" else "remapJar"
    tasks.register("verifySharedJar") {
        group = "verification"
        description = "Checks that the shared jar links against every Minecraft version it claims to support."
        val archive = tasks.named<AbstractArchiveTask>(distribution).flatMap { it.archiveFile }
        inputs.file(archive)
        val members = cohortMembers.map { "$it-$cohortLoader" }
        for (member in members) {
            rootProject.findProject(":$member")
                ?: error("$member is not configured. Pass -Pwwaypoints.targets=${members.joinToString(",")}")
            dependsOn(":$member:prepareSharedJarMember")
        }
        doLast {
            val problems = ArrayList<String>()
            val classes = ZipFile(archive.get().asFile).use { jar ->
                val config = jar.getInputStream(jar.getEntry("wwaypoints.client.mixins.json")).use { JsonSlurper().parse(it) as Map<*, *> }
                val mixinPackage = config["package"].toString().replace('.', '/') + "/"
                val registered = listOf("mixins", "client", "server").flatMap { config[it] as? List<*> ?: emptyList<Any>() }
                    .map { mixinPackage + it.toString().replace('.', '/') }.toSet()
                jar.entries().asSequence().filter { it.name.endsWith(".class") }.map { entry ->
                    ClassNode().also { node -> jar.getInputStream(entry).use { ClassReader(it).accept(node, ClassReader.SKIP_DEBUG) } }
                }.filterNot { type ->
                    // A packaged mixin that this target's config leaves out is never applied.
                    type.invisibleAnnotations.orEmpty().any { it.desc.endsWith("/Mixin;") } && type.name !in registered
                }.toList()
            }
            check(classes.isNotEmpty()) { "No classes in ${archive.get().asFile}" }
            for (member in members) {
                // The jar supplies a few compatibility classes under Minecraft package names itself.
                val list = rootProject.project(":$member").layout.buildDirectory.file("shared-jar/game-jars.txt")
                GameClasses(list.get().asFile.readLines().map(::File) + archive.get().asFile).use { game ->
                    var checked = 0
                    for (type in classes) for (reference in references(type)) {
                        checked++
                        if (!game.resolves(reference)) problems += "$member: ${type.name} -> $reference"
                    }
                    check(checked > 0) { "No Minecraft references were checked for $member" }
                    logger.lifecycle("{}: checked {} Minecraft references", member, checked)
                }
            }
            if (problems.isNotEmpty()) {
                throw GradleException("${archive.get().asFile.name} does not link on every version it claims:\n  " +
                    problems.joinToString("\n  "))
            }
        }
    }
}
