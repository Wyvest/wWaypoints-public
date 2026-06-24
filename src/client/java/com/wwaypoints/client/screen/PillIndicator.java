package com.wwaypoints.client.screen;

final class PillIndicator {
	float x0;
	float y0;
	float x1;
	float y1;
	float tx0;
	float ty0;
	float tx1;
	float ty1;
	boolean initialized;

	void setTarget(int nx0, int ny0, int nx1, int ny1) {
		this.tx0 = nx0;
		this.ty0 = ny0;
		this.tx1 = nx1;
		this.ty1 = ny1;
		if (!this.initialized || !UiAnimations.enabled()) {
			this.x0 = this.tx0;
			this.y0 = this.ty0;
			this.x1 = this.tx1;
			this.y1 = this.ty1;
			this.initialized = true;
		}
	}

	void tick(long dtMs) {
		if (this.initialized) {
			if (!UiAnimations.enabled()) {
				this.x0 = this.tx0;
				this.y0 = this.ty0;
				this.x1 = this.tx1;
				this.y1 = this.ty1;
				return;
			}
			float k = 1.0F - (float)Math.pow(0.5, Math.max(0L, dtMs) / 55.0);
			if (k < 0.0F) {
				k = 0.0F;
			}

			if (k > 1.0F) {
				k = 1.0F;
			}

			this.x0 = this.x0 + (this.tx0 - this.x0) * k;
			this.y0 = this.y0 + (this.ty0 - this.y0) * k;
			this.x1 = this.x1 + (this.tx1 - this.x1) * k;
			this.y1 = this.y1 + (this.ty1 - this.y1) * k;
		}
	}

	void snap() {
		if (this.initialized) {
			this.x0 = this.tx0;
			this.y0 = this.ty0;
			this.x1 = this.tx1;
			this.y1 = this.ty1;
		}
	}

	void reset() {
		this.initialized = false;
	}
}
