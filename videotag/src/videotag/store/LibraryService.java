package videotag.store;

import videotag.model.AppData;
import videotag.model.Library;
import videotag.model.VideoItem;

import java.io.File;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * 媒体库定位服务：把“逻辑库”解析成当前真实的磁盘路径。
 * 硬盘拔掉时返回 null（库处于离线状态，标签依然可浏览/编辑）。
 */
public class LibraryService {

    private final AppData data;
    private final Map<String, String> resolved = new HashMap<>();

    public LibraryService(AppData data) {
        this.data = data;
    }

    /** 首次挂载库目录：写入标记文件并记录卷信息。 */
    public void attach(Library lib, File dir) {
        String abs = dir.getAbsolutePath();
        lib.rootPath = abs;
        String marker = VolumeUtil.readMarker(dir);
        if (marker == null) {
            marker = lib.markerId == null || lib.markerId.isEmpty() ? VolumeUtil.newMarkerId() : lib.markerId;
            VolumeUtil.writeMarker(dir, marker);
        }
        lib.markerId = marker;
        lib.volumeSerial = VolumeUtil.serial(VolumeUtil.volumeRoot(dir.toPath()));
        lib.relFromVolume = VolumeUtil.relFromVolume(dir.toPath());
        lib.lastSeen = System.currentTimeMillis();
        resolved.put(lib.id, abs);
    }

    public void resolveAll() {
        resolved.clear();
        for (Library lib : data.libraries) resolve(lib);
    }

    public void invalidate(String libId) {
        resolved.remove(libId);
    }

    public void invalidateAll() {
        resolved.clear();
    }

    /** 返回库根目录，离线返回 null。 */
    public String root(Library lib) {
        if (lib == null) return null;
        if (resolved.containsKey(lib.id)) return resolved.get(lib.id);
        return resolve(lib);
    }

    private String resolve(Library lib) {
        String found = findNow(lib);
        resolved.put(lib.id, found);
        if (found != null && !found.equals(lib.rootPath)) {
            lib.rootPath = found;
            lib.lastSeen = System.currentTimeMillis();
        }
        return found;
    }

    private String findNow(Library lib) {
        // 1) 直接命中
        File direct = new File(lib.rootPath == null ? "" : lib.rootPath);
        if (direct.isDirectory() && identityOk(lib, direct)) return direct.getAbsolutePath();

        if (lib.volumeSerial == null || lib.volumeSerial.isEmpty()) {
            if (lib.relFromVolume == null) return null;
        }
        // 2) 按卷序列号在现有盘符中查找（盘符变化的情况）
        for (File root : VolumeUtil.listRoots()) {
            String serial = VolumeUtil.serial(root.getPath());
            if (serial != null && serial.equalsIgnoreCase(lib.volumeSerial)) {
                File cand = VolumeUtil.resolveFromVolume(root, lib.relFromVolume);
                if (cand.isDirectory() && identityOk(lib, cand)) return cand.getAbsolutePath();
            }
        }
        // 3) 兜底：按标记文件在现有盘符的同一相对位置查找
        for (File root : VolumeUtil.listRoots()) {
            File cand = VolumeUtil.resolveFromVolume(root, lib.relFromVolume);
            String marker = VolumeUtil.readMarker(cand);
            if (marker != null && marker.equals(lib.markerId)) return cand.getAbsolutePath();
        }
        return null;
    }

    private boolean identityOk(Library lib, File dir) {
        String marker = VolumeUtil.readMarker(dir);
        if (marker == null) return true; // 标记被删或无权限时，按路径/序列号信任
        return marker.equals(lib.markerId);
    }

    public File rootFile(Library lib) {
        String r = root(lib);
        return r == null ? null : new File(r);
    }

    /** 视频文件对象（不保证存在）。 */
    public File file(VideoItem v) {
        Library lib = data.library(v.libId);
        String root = root(lib);
        if (root == null) return null;
        return new File(root, v.rel.replace('/', File.separatorChar));
    }

    public File file(Library lib, String rel) {
        String root = root(lib);
        if (root == null) return null;
        return new File(root, rel.replace('/', File.separatorChar));
    }

    public boolean online(VideoItem v) {
        File f = file(v);
        return f != null && f.isFile();
    }

    public boolean online(Library lib) {
        return root(lib) != null;
    }

    /** 供外部手动指定新的库路径（重新定位）。 */
    public void relocate(Library lib, File dir) {
        attach(lib, dir);
    }

    public Path pathOf(VideoItem v) {
        File f = file(v);
        return f == null ? null : f.toPath();
    }
}
