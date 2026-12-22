package kr.yellowbear.yellowability;

import java.util.List;

/**
 * 가로·세로 변만 있는 다각형 경기장 계산. 꼭짓점은 {x, z} (블록 가운데 = 블록 좌표 + 0.5).
 * 번호 순서대로 잇고 마지막 점은 1번과 이어짐
 */
public final class Zone {
    private Zone() {}

    /** 잘못된 곳을 알려 주는 글. 괜찮으면 null */
    public static String check(List<double[]> v) {
        if (v.size() < 4) return "꼭짓점이 4개 이상이어야 다각형이 돼요. (지금 " + v.size() + "개)";
        for (int i = 0; i < v.size(); i++) {
            double[] a = v.get(i), b = v.get((i + 1) % v.size());
            if (a[0] != b[0] && a[1] != b[1])
                return (i + 1) + "번과 " + ((i + 1) % v.size() + 1) + "번이 대각선이에요. 이어지는 두 점은 X 나 Z 가 같아야 해요.";
            if (a[0] == b[0] && a[1] == b[1]) return (i + 1) + "번과 " + ((i + 1) % v.size() + 1) + "번이 같은 자리예요.";
        }
        if (Math.abs(area(v)) < 1) return "넓이가 없어요. 꼭짓점 순서를 확인해 주세요.";
        return null;
    }

    /** 부호 있는 넓이 (양수면 x→z 방향으로 반시계) */
    public static double area(List<double[]> v) {
        double s = 0;
        for (int i = 0; i < v.size(); i++) { double[] a = v.get(i), b = v.get((i + 1) % v.size()); s += a[0] * b[1] - b[0] * a[1]; }
        return s / 2;
    }

    public static boolean inside(List<double[]> v, double x, double z) {
        boolean in = false;
        for (int i = 0, j = v.size() - 1; i < v.size(); j = i++) {
            double[] a = v.get(i), b = v.get(j);
            if ((a[1] > z) != (b[1] > z) && x < (b[0] - a[0]) * (z - a[1]) / (b[1] - a[1]) + a[0]) in = !in;
        }
        return in;
    }

    /** 변 i 의 안쪽 방향 단위 벡터 */
    public static double[] inward(List<double[]> v, int i) {
        double[] a = v.get(i), b = v.get((i + 1) % v.size());
        double dx = Math.signum(b[0] - a[0]), dz = Math.signum(b[1] - a[1]), s = Math.signum(area(v));
        return new double[]{-dz * s, dx * s};
    }

    /** 변 i 위에서 (x,z) 에 가장 가까운 점 */
    public static double[] foot(List<double[]> v, int i, double x, double z) {
        double[] a = v.get(i), b = v.get((i + 1) % v.size());
        return new double[]{clamp(x, Math.min(a[0], b[0]), Math.max(a[0], b[0])), clamp(z, Math.min(a[1], b[1]), Math.max(a[1], b[1]))};
    }

    /** 가장 가까운 변 번호. insideOnly 면 그 변의 안쪽에 있는 경우만 (없으면 아무 변이나) */
    public static int nearest(List<double[]> v, double x, double z, boolean insideOnly) {
        int best = -1; double bd = Double.MAX_VALUE;
        for (int pass = 0; pass < 2 && best < 0; pass++)
            for (int i = 0; i < v.size(); i++) {
                double[] f = foot(v, i, x, z), n = inward(v, i);
                if (pass == 0 && insideOnly && (x - f[0]) * n[0] + (z - f[1]) * n[1] < -1e-6) continue;
                double d = Math.hypot(x - f[0], z - f[1]);
                if (d < bd) { bd = d; best = i; }
            }
        return best;
    }

    public static double dist(List<double[]> v, double x, double z) {
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < v.size(); i++) { double[] f = foot(v, i, x, z); bd = Math.min(bd, Math.hypot(x - f[0], z - f[1])); }
        return bd;
    }

    /** 꼭짓점 i 가 볼록한(안쪽 각이 90도인) 꼭짓점인지 */
    public static boolean convex(List<double[]> v, int i) {
        double[] p = v.get((i - 1 + v.size()) % v.size()), a = v.get(i), n = v.get((i + 1) % v.size());
        double cross = (a[0] - p[0]) * (n[1] - a[1]) - (a[1] - p[1]) * (n[0] - a[0]);
        return Math.signum(cross) == Math.signum(area(v));
    }

    /** 바깥 사각형 {minX, minZ, maxX, maxZ} */
    public static double[] box(List<double[]> v) {
        double[] r = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double[] p : v) { r[0] = Math.min(r[0], p[0]); r[1] = Math.min(r[1], p[1]); r[2] = Math.max(r[2], p[0]); r[3] = Math.max(r[3], p[1]); }
        return r;
    }

    /** 다각형 안에서 (x,z) 에 가장 가까운 점 (경계에서 in 만큼 안쪽) */
    public static double[] pull(List<double[]> v, double x, double z, double in) {
        if (inside(v, x, z) && dist(v, x, z) >= in) return new double[]{x, z};
        int i = nearest(v, x, z, false);
        double[] f = foot(v, i, x, z), n = inward(v, i);
        double[] q = {f[0] + n[0] * in, f[1] + n[1] * in};
        if (inside(v, q[0], q[1])) return q;
        // 오목한 모서리 근처: 두 방향으로 안쪽
        for (int k = 0; k < v.size(); k++) {
            double[] f2 = foot(v, k, q[0], q[1]), n2 = inward(v, k);
            if (Math.hypot(q[0] - f2[0], q[1] - f2[1]) < in + 0.01) { q[0] += n2[0] * in; q[1] += n2[1] * in; }
        }
        return inside(v, q[0], q[1]) ? q : null;
    }

    public static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
}
