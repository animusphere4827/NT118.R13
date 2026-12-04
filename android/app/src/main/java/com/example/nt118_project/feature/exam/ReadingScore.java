package com.example.nt118_project.feature.exam;

/**
 * Quy đổi gần đúng số câu đúng Reading (trên 100 câu) sang thang điểm TOEIC 5–495.
 * ETS không công bố bảng chính thức và mỗi đề quy đổi hơi khác nhau, nên đây chỉ là ước tính
 * theo các bảng tham khảo phổ biến: nội suy tuyến tính giữa các mốc rồi làm tròn tới bội số 5.
 */
public final class ReadingScore {
    private static final int[] RAW = {0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 96, 100};
    private static final int[] SCALED = {5, 25, 60, 115, 170, 225, 285, 340, 395, 445, 480, 495};

    private ReadingScore() { }

    /** Số câu đúng quy về thang 100 câu, vì đề thi thử có thể ít hơn 100 câu. */
    public static int raw(int correct, int total) {
        if (total <= 0) return 0;
        int clamped = Math.max(0, Math.min(correct, total));
        return (int) Math.round(clamped * 100.0 / total);
    }

    /** Điểm Reading ước tính, từ 5 đến 495, bội số của 5. */
    public static int scaled(int correct, int total) {
        int raw = raw(correct, total);
        for (int i = 1; i < RAW.length; i++) {
            if (raw <= RAW[i]) {
                double ratio = (raw - RAW[i - 1]) / (double) (RAW[i] - RAW[i - 1]);
                double score = SCALED[i - 1] + ratio * (SCALED[i] - SCALED[i - 1]);
                return Math.max(5, Math.min(495, (int) (Math.round(score / 5.0) * 5)));
            }
        }
        return 495;
    }
}
