package videotag.ui;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 自绘深色图片选择器（替代系统 JFileChooser）。
 * <p>
 * 面向“挑一张背景图”的场景：左边缩略图墙（像音乐软件的封面墙），右边大图预览，
 * 单击选中、双击进入文件夹或直接选用；顶部可粘贴路径回车跳转，也可一键跳到 图片 / 桌面 / 下载。
 */
public final class ImageChooser {

    private static final int TILE_W = 152;
    private static final int TILE_H = 132;
    private static final int THUMB_W = TILE_W - 8;
    private static final int THUMB_H = 92;

    private static final String[] EXT = {".jpg", ".jpeg", ".png", ".bmp", ".gif", ".webp"};

    /** 本次运行内记住上次浏览的位置。 */
    private static File lastDir;

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "videotag-img-thumb");
        t.setDaemon(true);
        return t;
    });
    private static final Map<String, Image> CACHE = new ConcurrentHashMap<>();

    private final UiKit.DarkDialog dialog;
    private final UiKit.WrapPanel grid = new UiKit.WrapPanel(12, 12);
    private final JScrollPane gridScroll;
    private final JLabel crumb = UiKit.label("", 11f, Theme.MUTED);
    private final JLabel hint = UiKit.label("单击选中 · 双击进入文件夹或直接选用", 11f, Theme.MUTED);
    private final JLabel previewName = UiKit.label("未选择图片", 12f, Theme.TEXT, true);
    private final JLabel previewInfo = UiKit.label(" ", 11f, Theme.MUTED);
    private final UiKit.DarkField pathField = new UiKit.DarkField("直接输入或粘贴图片/文件夹路径，回车跳转");
    private final UiKit.FlatButton ok = UiKit.primary("使用这张图片");
    private final Preview preview = new Preview();

    private File current;
    private File selected;
    private File result;

    private ImageChooser(Window owner, File initial) {
        dialog = new UiKit.DarkDialog(owner, "选择背景图片", 940, 660);

        JPanel top = new JPanel(new BorderLayout(10, 6));
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(4, 16, 8, 16));

        UiKit.FlatButton up = UiKit.ghost("↑ 上一级").compact();
        up.addActionListener(e -> navigate(current == null ? null : current.getParentFile()));
        UiKit.FlatButton refresh = UiKit.ghost("刷新").compact();
        refresh.addActionListener(e -> navigate(current));
        pathField.setPreferredSize(new Dimension(380, 32));
        pathField.addActionListener(e -> {
            File f = new File(pathField.getText().trim());
            navigate(f);
        });

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row1.setOpaque(false);
        row1.add(up);
        row1.add(pathField);
        row1.add(refresh);

        JPanel quick = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        quick.setOpaque(false);
        quick.add(UiKit.label("常用位置", 11f, Theme.MUTED));
        Map<String, File> shortcuts = shortcuts();
        for (Map.Entry<String, File> e : shortcuts.entrySet()) {
            if (e.getValue() == null || !e.getValue().isDirectory()) continue;
            UiKit.Chip chip = UiKit.chip(e.getKey(), Theme.ACCENT, false, () -> navigate(e.getValue()));
            quick.add(chip);
        }
        quick.add(Box.createHorizontalStrut(8));
        quick.add(crumb);

        JPanel topLeft = new JPanel();
        topLeft.setOpaque(false);
        topLeft.setLayout(new javax.swing.BoxLayout(topLeft, javax.swing.BoxLayout.Y_AXIS));
        row1.setAlignmentX(Component.LEFT_ALIGNMENT);
        quick.setAlignmentX(Component.LEFT_ALIGNMENT);
        topLeft.add(row1);
        topLeft.add(Box.createVerticalStrut(6));
        topLeft.add(quick);
        top.add(topLeft, BorderLayout.CENTER);
        dialog.body().add(top, BorderLayout.NORTH);

        gridScroll = UiKit.scroll(grid);
        gridScroll.setBorder(BorderFactory.createEmptyBorder());
        UiKit.middleDragScroll(gridScroll);
        JPanel clip = UiKit.clipHost(new BorderLayout());
        clip.add(gridScroll, BorderLayout.CENTER);

        // 右侧大图预览
        JPanel right = new JPanel(new BorderLayout(0, 8));
        right.setOpaque(false);
        right.setPreferredSize(new Dimension(268, 0));
        right.setBorder(new EmptyBorder(0, 12, 8, 16));
        preview.setPreferredSize(new Dimension(252, 176));
        preview.setMinimumSize(new Dimension(252, 176));
        UiKit.RoundedPanel pv = new UiKit.RoundedPanel(10, Theme.alpha(Theme.SURFACE_2, 200), Theme.LINE);
        pv.setLayout(new BorderLayout());
        pv.setBorder(new EmptyBorder(6, 6, 6, 6));
        pv.add(preview, BorderLayout.CENTER);

        JPanel meta = new JPanel();
        meta.setOpaque(false);
        meta.setLayout(new javax.swing.BoxLayout(meta, javax.swing.BoxLayout.Y_AXIS));
        previewName.setAlignmentX(Component.LEFT_ALIGNMENT);
        previewInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        meta.add(previewName);
        meta.add(Box.createVerticalStrut(4));
        meta.add(previewInfo);

        right.add(pv, BorderLayout.NORTH);
        right.add(meta, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(clip, BorderLayout.CENTER);
        center.add(right, BorderLayout.EAST);
        JPanel centerWrap = new JPanel(new BorderLayout());
        centerWrap.setOpaque(false);
        centerWrap.setBorder(new EmptyBorder(0, 16, 0, 0));
        centerWrap.add(center, BorderLayout.CENTER);
        dialog.body().add(centerWrap, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(10, 0));
        bottom.setOpaque(false);
        bottom.setBorder(new EmptyBorder(8, 16, 2, 16));
        bottom.add(hint, BorderLayout.CENTER);
        dialog.body().add(bottom, BorderLayout.SOUTH);

        ok.setEnabled(false);
        ok.addActionListener(e -> chooseSelected());
        UiKit.FlatButton cancel = UiKit.ghost("取消");
        cancel.addActionListener(e -> dialog.dispose());
        dialog.buttons(cancel, ok);

        installKeys();
        navigate(initial != null && initial.exists() ? initial : startDir());
    }

    /** 选择一张背景图片；用户取消返回 null。 */
    public static File choose(Window owner) {
        return choose(owner, null);
    }

    /** 从指定位置开始浏览（传图片则选中它，传目录则进入它）。 */
    public static File choose(Window owner, File initial) {
        ImageChooser ic = new ImageChooser(owner, initial);
        ic.dialog.showDialog();
        if (ic.result != null && ic.result.isFile()) lastDir = ic.result.getParentFile();
        return ic.result;
    }

    // ------------------------------------------------------------ 目录与文件

    private static File startDir() {
        if (lastDir != null && lastDir.isDirectory()) return lastDir;
        File pics = new File(System.getProperty("user.home", "."), "Pictures");
        if (pics.isDirectory()) return pics;
        return new File(System.getProperty("user.home", "."));
    }

    private static Map<String, File> shortcuts() {
        String home = System.getProperty("user.home", ".");
        Map<String, File> m = new LinkedHashMap<>();
        m.put("图片", new File(home, "Pictures"));
        m.put("桌面", new File(home, "Desktop"));
        m.put("下载", new File(home, "Downloads"));
        m.put("文档", new File(home, "Documents"));
        return m;
    }

    private void navigate(File dir) {
        File target = dir;
        if (target == null) target = startDir();
        if (!target.isDirectory()) {
            // 允许直接粘贴一个图片文件：跳到它所在目录并选中它
            if (target.isFile()) {
                File parent = target.getParentFile();
                if (parent != null) {
                    navigate(parent);
                    selectFile(target);
                    return;
                }
            }
            hint.setText("目录不存在：" + target.getAbsolutePath());
            return;
        }
        current = target;
        pathField.setText(target.getAbsolutePath());
        pathField.setCaretPosition(0);
        pathField.setScrollOffset(0);
        rebuild();
    }

    private void rebuild() {
        grid.removeAll();
        selected = null;
        ok.setEnabled(false);
        preview.setImage(null);
        previewName.setText("未选择图片");
        previewInfo.setText(" ");

        List<File> dirs = new ArrayList<>();
        List<File> images = new ArrayList<>();
        try (var stream = Files.newDirectoryStream(current.toPath())) {
            for (Path p : stream) {
                File f = p.toFile();
                if (f.isDirectory()) dirs.add(f);
                else if (isImage(f)) images.add(f);
            }
        } catch (Exception ex) {
            hint.setText("无法读取这个目录：" + ex.getMessage());
        }
        dirs.sort(Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
        images.sort(Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));

        if (current.getParentFile() != null) {
            grid.add(new PicTile(current.getParentFile(), true, "..　上一级"));
        }
        for (File f : dirs) grid.add(new PicTile(f, true));
        for (File f : images) grid.add(new PicTile(f, false));

        crumb.setText(current.getAbsolutePath());
        hint.setText("当前文件夹：" + images.size() + " 张图片（共 " + (dirs.size() + images.size())
                + " 项） · 单击选中，双击进入文件夹或直接选用");
        grid.revalidate();
        grid.repaint();
        gridScroll.getVerticalScrollBar().setValue(0);
    }

    private static boolean isImage(File f) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        for (String e : EXT) if (n.endsWith(e)) return true;
        return false;
    }

    private void selectFile(File f) {
        for (Component c : grid.getComponents()) {
            if (c instanceof PicTile && f.equals(((PicTile) c).file)) {
                select((PicTile) c);
                return;
            }
        }
    }

    private void select(PicTile tile) {
        for (Component c : grid.getComponents()) {
            if (c instanceof PicTile) ((PicTile) c).setSelected(c == tile);
        }
        selected = tile.file;
        if (tile.dir) {
            preview.setImage(null);
            previewName.setText(tile.file.getName());
            previewInfo.setText("文件夹 · 双击进入");
            ok.setEnabled(false);
            return;
        }
        Image cached = CACHE.get(key(selected));
        preview.setImage(cached);
        previewName.setText(selected.getName());
        previewInfo.setText(describe(selected));
        ok.setEnabled(true);
        if (cached == null) {
            requestImage(selected, 560, img -> {
                preview.setImage(img);
                if (selected != null && selected.equals(tile.file)) previewInfo.setText(describe(selected));
            });
        }
    }

    private void chooseSelected() {
        if (selected == null || !selected.isFile()) return;
        result = selected;
        dialog.dispose();
    }

    private static String describe(File f) {
        StringBuilder sb = new StringBuilder();
        sb.append(formatSize(f.length()));
        Image img = CACHE.get(key(f));
        if (img != null) sb.append(" · ").append(img.getWidth(null)).append('×').append(img.getHeight(null));
        return sb.toString();
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024L * 1024L) return String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    // ------------------------------------------------------------ 键盘

    private void installKeys() {
        bind("ENTER", this::activate);
        bind("ESCAPE", () -> dialog.dispose());
    }

    private void bind(String key, Runnable action) {
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(key), "ic-" + key);
        dialog.getRootPane().getActionMap().put("ic-" + key, new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                if (owner instanceof javax.swing.text.JTextComponent) return;
                action.run();
            }
        });
    }

    private void activate() {
        if (selected == null) return;
        if (selected.isDirectory()) navigate(selected);
        else chooseSelected();
    }

    // ------------------------------------------------------------ 缩略图加载

    private static String key(File f) {
        return f.getAbsolutePath();
    }

    private static void requestImage(File f, int max, java.util.function.Consumer<Image> onReady) {
        if (f == null || !f.isFile()) return;
        Image cached = CACHE.get(key(f));
        if (cached != null) {
            onReady.accept(cached);
            return;
        }
        POOL.submit(() -> {
            Image img = load(f, max);
            if (img == null) return;
            if (CACHE.size() > 400) CACHE.clear();
            CACHE.put(key(f), img);
            SwingUtilities.invokeLater(() -> onReady.accept(img));
        });
    }

    /** 只读解码：按需下采样，避免选图时把几十张 4K 图全量读进内存。 */
    private static Image load(File f, int max) {
        try (ImageInputStream in = ImageIO.createImageInputStream(f)) {
            if (in == null) return null;
            Iterator<ImageReader> it = ImageIO.getImageReaders(in);
            if (!it.hasNext()) return null;
            ImageReader reader = it.next();
            try {
                reader.setInput(in, true, true);
                int w = reader.getWidth(0);
                int h = reader.getHeight(0);
                int scale = Math.max(1, Math.max(w / max, h / max));
                ImageReadParam p = reader.getDefaultReadParam();
                p.setSourceSubsampling(scale, scale, 0, 0);
                return reader.read(0, p);
            } finally {
                reader.dispose();
            }
        } catch (Exception ex) {
            return null;
        }
    }

    // ------------------------------------------------------------ 组件

    /** 缩略图/文件夹磁贴。 */
    private final class PicTile extends JComponent {
        private final File file;
        private final boolean dir;
        private final String alias;
        private Image thumb;
        private boolean hover;
        private boolean selected;

        PicTile(File file, boolean isDir) {
            this(file, isDir, null);
        }

        PicTile(File file, boolean isDir, String alias) {
            this.file = file;
            this.dir = isDir;
            this.alias = alias;
            setPreferredSize(new Dimension(TILE_W, TILE_H));
            setMinimumSize(new Dimension(TILE_W, TILE_H));
            setMaximumSize(new Dimension(TILE_W, TILE_H));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(file.getAbsolutePath());
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getButton() != MouseEvent.BUTTON1) return;
                    if (PicTile.this.dir) {
                        if (e.getClickCount() >= 2) navigate(PicTile.this.file);
                        else select(PicTile.this);
                    } else {
                        select(PicTile.this);
                        if (e.getClickCount() >= 2) chooseSelected();
                    }
                }
            });
            if (!isDir) {
                Image cached = CACHE.get(key(file));
                if (cached != null) thumb = cached;
                else requestImage(file, 320, img -> {
                    thumb = img;
                    repaint();
                });
            }
        }

        void setSelected(boolean on) {
            if (selected == on) return;
            selected = on;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            UiKit.aa(g);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                g.dispose();
                return;
            }
            g.clipRect(0, 0, w, h);

            g.setColor(selected ? Theme.alpha(Theme.ACCENT, 34)
                    : hover ? Theme.alpha(Theme.SURFACE_2, 235) : Theme.alpha(Theme.SURFACE, 208));
            g.fill(new RoundRectangle2D.Double(0, 0, w - 1, h - 1, 10, 10));

            int ix = 4;
            int iy = 4;
            RoundRectangle2D box = new RoundRectangle2D.Double(ix, iy, THUMB_W, THUMB_H, 8, 8);
            Graphics2D gi = (Graphics2D) g.create();
            gi.clip(box);
            gi.setColor(Theme.BG_2);
            gi.fill(box);
            if (dir) {
                drawFolder(gi, ix + THUMB_W / 2.0, iy + THUMB_H / 2.0, 46);
            } else if (thumb != null) {
                UiKit.paintCover(gi, thumb, ix, iy, THUMB_W, THUMB_H);
            } else {
                gi.setColor(Theme.MUTED);
                gi.setFont(Theme.font(10f));
                FontMetrics fm = gi.getFontMetrics();
                String t = "加载中…";
                gi.drawString(t, ix + (THUMB_W - fm.stringWidth(t)) / 2, iy + THUMB_H / 2);
            }
            gi.dispose();

            String name = alias != null ? alias : file.getName();
            if (name == null || name.isEmpty()) name = file.getPath();
            g.setFont(Theme.font(11f, false));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(selected ? Theme.TEXT : Theme.TEXT_2);
            g.drawString(UiKit.ellipsize(fm, name, THUMB_W - 4), ix + 2, iy + THUMB_H + 15);

            g.setFont(Theme.font(10f, false));
            FontMetrics fm2 = g.getFontMetrics();
            g.setColor(Theme.MUTED);
            String sub = alias != null ? "" : dir ? "文件夹" : formatSize(file.length());
            g.drawString(UiKit.ellipsize(fm2, sub, THUMB_W - 4), ix + 2, iy + THUMB_H + 30);

            g.setStroke(new BasicStroke(selected ? 2f : 1f));
            g.setColor(selected ? Theme.ACCENT : hover ? Theme.LINE_HI : Theme.LINE);
            g.draw(new RoundRectangle2D.Double(0.8, 0.8, w - 1.8, h - 1.8, 10, 10));
            g.dispose();
        }

        private void drawFolder(Graphics2D g, double cx, double cy, double s) {
            double x = cx - s / 2;
            double y = cy - s * 0.34;
            java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double();
            p.moveTo(x, y + s * 0.12);
            p.lineTo(x + s * 0.34, y + s * 0.12);
            p.lineTo(x + s * 0.44, y);
            p.lineTo(x + s, y);
            p.lineTo(x + s, y + s * 0.62);
            p.lineTo(x, y + s * 0.62);
            p.closePath();
            g.setColor(Theme.alpha(Theme.ACCENT_HI, 210));
            g.fill(p);
        }
    }

    /** 右侧大图预览。 */
    private static final class Preview extends JComponent {
        private Image image;

        Preview() {
            setOpaque(false);
        }

        void setImage(Image img) {
            this.image = img;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            UiKit.aa(g);
            int w = getWidth();
            int h = getHeight();
            g.setColor(Theme.BG_2);
            g.fill(new RoundRectangle2D.Double(0, 0, w, h, 8, 8));
            if (image != null) {
                Graphics2D gi = (Graphics2D) g.create();
                gi.clip(new RoundRectangle2D.Double(0, 0, w, h, 8, 8));
                // 完整显示（contain），避免裁掉主体，方便判断做背景好不好看
                double iw = image.getWidth(null);
                double ih = image.getHeight(null);
                if (iw > 0 && ih > 0) {
                    double scale = Math.min(w / iw, h / ih);
                    int dw = (int) Math.round(iw * scale);
                    int dh = (int) Math.round(ih * scale);
                    gi.drawImage(image, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
                }
                gi.dispose();
            } else {
                g.setColor(Theme.MUTED);
                g.setFont(Theme.font(11f));
                FontMetrics fm = g.getFontMetrics();
                String t = "选中图片后在这里预览";
                g.drawString(t, (w - fm.stringWidth(t)) / 2, h / 2);
            }
            g.dispose();
        }
    }

    /** 兼容旧的调用方式。 */
    static File chooseCompat(Window owner) {
        return choose(owner);
    }
}
