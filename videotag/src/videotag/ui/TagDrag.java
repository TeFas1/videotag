package videotag.ui;

import videotag.model.VideoItem;

import javax.swing.JComponent;
import javax.swing.TransferHandler;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 拖拽到侧栏大类时使用的内部载荷（只在应用内有效）。 */
public final class TagDrag {

    public static final DataFlavor FLAVOR;

    static {
        try {
            FLAVOR = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType + ";class=" + Payload.class.getName());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private TagDrag() {
    }

    /** 拖拽进入/悬停时：只接受本应用的内部载荷，系统文件拖拽一律拒绝。 */
    public static boolean accepts(java.awt.dnd.DropTargetDragEvent e) {
        return e != null && e.isDataFlavorSupported(FLAVOR);
    }

    public static boolean accepts(java.awt.dnd.DropTargetDropEvent e) {
        return e != null && e.isDataFlavorSupported(FLAVOR);
    }

    public static Payload payloadOf(java.awt.dnd.DropTargetDropEvent e) {
        try {
            Object o = e.getTransferable().getTransferData(FLAVOR);
            return o instanceof Payload ? (Payload) o : null;
        } catch (Exception ex) {
            return null;
        }
    }

    public static final class Payload {
        public final List<VideoItem> videos = new ArrayList<>();
        public final String libId;
        /** 不为 null 表示拖的是文件夹。 */
        public final String dir;
        public final String label;

        private Payload(String libId, String dir, String label) {
            this.libId = libId;
            this.dir = dir;
            this.label = label;
        }

        public static Payload video(VideoItem v, String label) {
            Payload p = new Payload(null, null, label);
            if (v != null) p.videos.add(v);
            return p;
        }

        public static Payload folder(String libId, String dir, String label) {
            return new Payload(libId, dir, label);
        }

        public boolean isFolder() {
            return dir != null;
        }
    }

    /** 给卡片/磁贴安装拖拽源。 */
    public static TransferHandler source(Supplier<Payload> supplier) {
        return new TransferHandler() {
            @Override
            public int getSourceActions(JComponent c) {
                return COPY;
            }

            @Override
            protected Transferable createTransferable(JComponent c) {
                Payload p = supplier.get();
                if (p == null) return null;
                return new Transferable() {
                    @Override
                    public DataFlavor[] getTransferDataFlavors() {
                        return new DataFlavor[]{FLAVOR};
                    }

                    @Override
                    public boolean isDataFlavorSupported(DataFlavor flavor) {
                        return FLAVOR.equals(flavor);
                    }

                    @Override
                    public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                        if (!FLAVOR.equals(flavor)) throw new UnsupportedFlavorException(flavor);
                        return p;
                    }
                };
            }
        };
    }
}
