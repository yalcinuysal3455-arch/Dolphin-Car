package me.aap.fermata.drive;

import java.util.List;

/** The route geometry and the progress on it. Has no Android dependencies to be easily testable. */
public final class Route {
	private static final double M_PER_DEG = 111320;

	/** A maneuver, the types are the same as in Valhalla. */
	public static final class Step {
		public final int type;
		/** Index of the point where the maneuver begins. */
		public final int begin;
		public final double seconds;
		public final int exit;
		public final String street;
		public final String text;
		public final String alert;

		public Step(int type, int begin, double seconds, int exit, String street, String text,
								String alert) {
			this.type = type;
			this.begin = begin;
			this.seconds = seconds;
			this.exit = exit;
			this.street = street;
			this.text = text;
			this.alert = alert;
		}

		public boolean isDestination() {
			return (type >= 4) && (type <= 6);
		}
	}

	/** Encoded polyline with 6 digits. */
	public final String shape;
	public final List<Step> steps;
	private final double[] lat;
	private final double[] lon;
	/** Meters from the start. */
	private final double[] sum;
	private final int[] limits;
	private int segment;
	private double along;
	private double offset;

	public Route(String shape, List<Step> steps) {
		this.shape = shape;
		this.steps = steps;
		int n = 0;
		for (int i = 0; i < shape.length(); i++) if (shape.charAt(i) - 63 < 0x20) n++;
		n /= 2;
		if ((n < 2) || steps.isEmpty()) throw new IllegalArgumentException("Empty route");
		lat = new double[n];
		lon = new double[n];
		sum = new double[n];
		limits = new int[n];
		int[] pos = {0};
		long y = 0;
		long x = 0;
		for (int i = 0; i < n; i++) {
			lat[i] = (y += next(shape, pos)) / 1e6;
			lon[i] = (x += next(shape, pos)) / 1e6;
			if (i > 0) sum[i] = sum[i - 1] + distance(lat[i - 1], lon[i - 1], lat[i], lon[i]);
		}
	}

	private static long next(String s, int[] pos) {
		long r = 0;
		for (int shift = 0; ; shift += 5) {
			int b = s.charAt(pos[0]++) - 63;
			r |= (long) (b & 0x1F) << shift;
			if (b < 0x20) break;
		}
		return ((r & 1) != 0) ? ~(r >> 1) : (r >> 1);
	}

	static double distance(double lat1, double lon1, double lat2, double lon2) {
		double y = (lat2 - lat1) * M_PER_DEG;
		double x = (lon2 - lon1) * M_PER_DEG * Math.cos(Math.toRadians((lat1 + lat2) / 2));
		return Math.sqrt(x * x + y * y);
	}

	/** Moves to the nearest point of the route and returns the distance to it. */
	public double update(double la, double lo) {
		// The route may cross itself: first look around the current position
		if (!find(la, lo, Math.max(0, segment - 5), along + 1500, 50)) {
			find(la, lo, 0, Double.MAX_VALUE, Double.MAX_VALUE);
		}
		return offset;
	}

	private boolean find(double la, double lo, int from, double to, double max) {
		double kx = M_PER_DEG * Math.cos(Math.toRadians(la));
		double best = Double.MAX_VALUE;
		double bestT = 0;
		int bestI = 0;
		for (int i = from; (i < lat.length - 1) && (sum[i] <= to); i++) {
			double ax = (lon[i] - lo) * kx;
			double ay = (lat[i] - la) * M_PER_DEG;
			double dx = (lon[i + 1] - lon[i]) * kx;
			double dy = (lat[i + 1] - lat[i]) * M_PER_DEG;
			double len = dx * dx + dy * dy;
			double t = (len == 0) ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / len));
			double px = ax + dx * t;
			double py = ay + dy * t;
			double d = Math.sqrt(px * px + py * py);
			if (d < best) {
				best = d;
				bestT = t;
				bestI = i;
			}
		}
		if (best > max) return false;
		segment = bestI;
		offset = best;
		along = sum[bestI] + (sum[bestI + 1] - sum[bestI]) * bestT;
		return true;
	}

	/** Index of the current segment. */
	public int getSegment() {
		return segment;
	}

	public double getLength() {
		return sum[sum.length - 1];
	}

	public double getRemaining() {
		return getLength() - along;
	}

	/** Index of the next maneuver, the last one is the destination. */
	public int getNextStep() {
		for (int i = 1; i < steps.size(); i++) {
			if (sum[steps.get(i).begin] > along + 3) return i;
		}
		return steps.size() - 1;
	}

	public double getDistanceTo(int step) {
		return Math.max(0, sum[steps.get(step).begin] - along);
	}

	public double getRemainingSeconds() {
		int n = getNextStep();
		double s = 0;
		for (int i = n; i < steps.size(); i++) s += steps.get(i).seconds;
		Step cur = steps.get(Math.max(0, n - 1));
		double len = sum[steps.get(n).begin] - sum[cur.begin];
		return (len <= 0) ? s : s + cur.seconds * Math.min(1, getDistanceTo(n) / len);
	}

	public void setLimit(int begin, int end, int kmh) {
		for (int i = Math.max(0, begin); (i < end) && (i < limits.length); i++) limits[i] = kmh;
	}

	/** The speed limit on the current segment, 0 - unknown. */
	public int getLimit() {
		return limits[segment];
	}
}
