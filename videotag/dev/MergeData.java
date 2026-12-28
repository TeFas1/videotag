import videotag.model.AppData;
import videotag.store.DataTransfer;
import videotag.store.Store;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * 开发期工具（不属于产品代码）：把一个 data 目录的 catalog.json 合并进另一个。
 * <p>
 * 用于把历史上分散的 out\data 与 dist\VideoTag\data 合成一份：
 * <pre>
 *   java -cp build\classes;devout MergeData out\data\catalog.json dist\VideoTag\data\catalog.json
 * </pre>
 * 目标文件会先备份为 catalog.before-merge-&lt;时间&gt;.json，源文件保持不动。
 */
public class MergeData {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("用法：java MergeData <源 catalog.json> <目标 catalog.json>");
            System.out.println("说明：把源合并进目标，目标先备份，源保持不动。");
            return;
        }
        Path src = Paths.get(args[0]);
        Path dst = Paths.get(args[1]);
        if (!Files.isRegularFile(src)) {
            System.out.println("[跳过] 源文件不存在：" + src);
            return;
        }
        if (!Files.isRegularFile(dst)) {
            Files.createDirectories(dst.getParent());
            Files.copy(src, dst);
            System.out.println("[完成] 目标不存在，已直接复制：" + dst);
            return;
        }

        AppData current = new Store(dst).loadReadOnly();
        AppData incoming = DataTransfer.read(src);
        DataTransfer.Report rep = DataTransfer.mergeInto(current, incoming);

        String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT)
                .format(new java.util.Date());
        Path backup = dst.resolveSibling("catalog.before-merge-" + stamp + ".json");
        Files.copy(dst, backup, StandardCopyOption.REPLACE_EXISTING);
        new Store(dst).save(current);

        System.out.println("[完成] 已合并：" + src + " → " + dst);
        System.out.println("       " + rep.text());
        System.out.println("       备份：" + backup);
    }
}
