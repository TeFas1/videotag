import videotag.store.Thumbs;

/** 开发期临时工具：打印 ffmpeg 探测结果与来源，验证"随包内置"是否被正确识别。 */
public class ProbeFfmpeg {

    public static void main(String[] args) {
        System.out.println("hasFfmpeg = " + Thumbs.hasFfmpeg());
        System.out.println("source    = " + Thumbs.ffmpegSource());
    }
}
