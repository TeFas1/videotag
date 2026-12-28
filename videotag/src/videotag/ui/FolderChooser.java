package videotag.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 自绘深色目录选择器，替代系统 JFileChooser：
 * 系统选择框在本主题下会出现“按钮白底白字”，且目录双击只选中不进入。
 * <p>
 * 交互：顶部盘符 + 可编辑路径（回车跳转）+ 上一级；中间单击选中、双击（或回车）进入子文件夹；
 * 底部明确显示将要选择的路径，配「取消 / 选择此文件夹」两个高对比度按钮。
 */
public final class FolderChooser {

    private static final int W = 780;
    private static final int H = 500;
    private static final int ROW_H = 32;

    /** 本次运行内记住上次浏览的位置，避免每次都从根目录开始。 */
    private static File lastDir;

    private final File rootLimit;
    private final List<FolderRow> rows = new ArrayList<>();
    private final UiKit.ScrollColumn list = UiKit.scrollColumn();
    private final JLabel crumb = UiKit.label("", 12f, Theme.TEXT, true);
    private final JLabel hint = UiKit.label("", 10.5f, Theme.MUTED);
    private final JLabel error = UiKit.label(" ", 10.5f, Theme.DANGER);
    private final JLabel picked = UiKit.label("", 11f, Theme.TEXT_2);
    private final UiKit.DarkField pathField = new UiKit.DarkField("直接输入或粘贴文件夹路径，回车跳转");
    private final UiKit.FlatButton up = UiKit.ghost("↑ 上一级").compact();
    private final UiKit.FlatButton refresh = UiKit.ghost("刷新").compact();
    private final UiKit.FlatButton ok = UiKit.primary("选择此文件夹");

    private UiKit.DarkDialog dialog;
    private File current;
    private File selected;
    private File result;

    private FolderChooser(Window owner, String title, File initial, File rootLimit) {
        this.rootLimit = normalize(rootLimit);
        buildUi(owner, title);
        navigate(startDir(initial), null);
    }

    /** 选择目录；rootLimit 不为空时不允许浏览到该目录之外（如“只能在本媒体库内移动”）。 */
    public static File choose(Window owner, String title, File initial, File rootLimit) {
        FolderChooser fc = new FolderChooser(owner, title, initial, rootLimit);
        fc.dialog.showDialog();
        if (fc.result != null && fc.result.isDirectory()) lastDir = fc.result;
        return fc.result;
    }

    // ------------------------------------------------------------ 构建界面

    private void buildUi(Window owner, String title) {
        dialog = new UiKit.DarkDialog(owner, title);
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setOpaque(false);
        wrap.setPreferredSize(new Dimension(W, H));

        wrap.add(topBar(), BorderLayout.NORTH);

        JScrollPane sp = UiKit.scroll(list);
        UiKit.middleDragScroll(sp);
        JPanel listWrap = new JPanel(new BorderLayout());
        listWrap.setOpaque(false);
        listWrap.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.LINE),
                new EmptyBorder(6, 6, 6, 4)));
        listWrap.add(sp, BorderLayout.CENTER);
        wrap.add(listWrap, BorderLayout.CENTER);

        wrap.add(bottomBar(), BorderLayout.SOUTH);
        dialog.body().add(wrap, BorderLayout.CENTER);

        UiKit.FlatButton cancel = UiKit.ghost("取消");
        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> approve());
        dialog.buttons(cancel, ok);
        dialog.setResizable(false);

        // 回车进入选中的子文件夹；退格回上一级（输入框内的回车/退格仍优先由输入框处理）
        dialog.getRootPane().registerKeyboardAction(e -> enterSelected(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.getRootPane().registerKeyboardAction(e -> goUp(),
                KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        pathField.addActionListener(e -> navigate(new File(pathField.getText().trim()), null));
        up.addActionListener(e -> goUp());
        refresh.addActionListener(e -> navigate(current, selected));
    }

    private JComponent topBar() {
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));

        UiKit.WrapPanel drives = new UiKit.WrapPanel(6, 6);
        drives.setAlignmentX(Component.LEFT_ALIGNMENT);
        drives.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        JLabel where = UiKit.label("位置", 11f, Theme.MUTED);
        drives.add(where);
        if (rootLimit != null) {
            UiKit.FlatButton root = UiKit.ghost(rootLimit.getAbsolutePath()).compact();
            root.setFont(Theme.font(11f));
            root.addActionListener(e -> navigate(rootLimit, null));
            drives.add(root);
            drives.add(UiKit.label("（只能选择该目录内的文件夹）", 10.5f, Theme.WARN));
        } else {
            File[] roots = File.listRoots();
            if (roots != null) {
                for (File r : roots) {
                    if (!r.isDirectory()) continue;
                    UiKit.FlatButton b = UiKit.ghost(displayRoot(r)).compact();
                    b.setFont(Theme.font(11f));
                    b.setToolTipText(r.getAbsolutePath());
                    b.addActionListener(e -> navigate(r, null));
                    drives.add(b);
                }
            }
        }
        box.add(drives);
        box.add(Box.createVerticalStrut(8));

        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(up);
        left.add(Box.createHorizontalStrut(6));
        left.add(refresh);
        row.add(left, BorderLayout.WEST);
        pathField.setPreferredSize(new Dimension(380, 34));
        row.add(pathField, BorderLayout.CENTER);
        box.add(row);
        box.add(Box.createVerticalStrut(6));

        JPanel crumbRow = new JPanel(new BorderLayout(6, 0));
        crumbRow.setOpaque(false);
        crumbRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        crumbRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        crumbRow.add(crumb, BorderLayout.WEST);
        crumbRow.add(hint, BorderLayout.EAST);
        box.add(crumbRow);
        box.add(Box.createVerticalStrut(2));
        error.setAlignmentX(Component.LEFT_ALIGNMENT);
        error.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        box.add(error);
        return box;
    }

    private JComponent bottomBar() {
        JPanel box = new JPanel(new BorderLayout(8, 0));
        box.setOpaque(false);
        box.setBorder(new EmptyBorder(8, 0, 0, 0));
        picked.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(picked, BorderLayout.WEST);
        return box;
    }

    // ------------------------------------------------------------ 导航

    private void navigate(File dir, File selectAfter) {
        File target = normalize(dir);
        if (target == null || !target.isDirectory()) {
            showError("路径不存在或不是文件夹：" + (dir == null ? "" : dir.getAbsolutePath()));
            return;
        }
        if (rootLimit != null && !isInside(target, rootLimit)) {
            showError("只能在媒体库目录内选择：" + rootLimit.getAbsolutePath());
            return;
        }
        if (!Files.isReadable(target.toPath())) {
            showError("没有权限读取这个文件夹：" + target.getAbsolutePath());
            return;
        }
        current = target;
        selected = selectAfter != null && selectAfter.isDirectory() ? selectAfter : null;
        clearError();
        pathField.setText(target.getAbsolutePath());
        crumb.setText(target.getAbsolutePath());
        crumb.setToolTipText(target.getAbsolutePath());
        rebuildRows();
        up.setEnabled(rootLimit != null ? !same(target, rootLimit) : parentOf(target) != null);
        updateFooter();
        SwingUtilities.invokeLater(() -> pathField.setCaretPosition(pathField.getText().length()));
    }

    private void rebuildRows() {
        rows.clear();
        list.removeAll();
        File[] children = current.listFiles(File::isDirectory);
        List<File> dirs = new ArrayList<>();
        if (children != null) {
            for (File f : children) if (visible(f)) dirs.add(f);
        }
        dirs.sort(Comparator.comparing((File f) -> f.getName().toLowerCase(Locale.ROOT)));

        JScrollPane host = findScroll(list);
        if (dirs.isEmpty()) {
            JLabel empty = UiKit.label("（这个文件夹里没有子文件夹）", 11f, Theme.MUTED);
            empty.setBorder(new EmptyBorder(10, 10, 10, 10));
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            list.add(empty);
        } else {
            for (File d : dirs) {
                FolderRow r = new FolderRow(d, countChildren(d));
                rows.add(r);
                list.add(r);
                if (host != null) UiKit.middleDrag(r, host);
            }
        }
        hint.setText(dirs.size() + " 个子文件夹");
        list.revalidate();
        list.repaint();
    }

    private static JScrollPane findScroll(Component c) {
        Component p = c;
        while (p != null) {
            if (p instanceof JScrollPane) return (JScrollPane) p;
            p = p.getParent();
        }
        return null;
    }

    private void enterSelected() {
        if (selected != null && selected.isDirectory() && !same(selected, current)) {
            navigate(selected, null);
        }
    }

    private void goUp() {
        File parent = parentOf(current);
        if (parent == null) return;
        if (rootLimit != null && !isInside(parent, rootLimit)) return;
        navigate(parent, current);
    }

    private void approve() {
        File target = selected != null && selected.isDirectory() ? selected : current;
        if (target == null) return;
        if (rootLimit != null && !isInside(target, rootLimit)) {
            showError("只能在媒体库目录内选择：" + rootLimit.getAbsolutePath());
            return;
        }
        result = target;
        dialog.dispose();
    }

    // ------------------------------------------------------------ 状态

    private void select(File dir) {
        selected = dir;
        for (FolderRow r : rows) r.setActive(same(r.dir, dir));
        updateFooter();
    }

    private void updateFooter() {
        File target = selected != null ? selected : current;
        picked.setText("将选择：" + (target == null ? "" : target.getAbsolutePath()));
        ok.setText(selected != null && !same(selected, current)
                ? "选择「" + selected.getName() + "」" : "选择此文件夹");
    }

    private void showError(String text) {
        error.setText(text);
        error.setToolTipText(text);
    }

    private void clearError() {
        error.setText(" ");
        error.setToolTipText(null);
    }

    // ------------------------------------------------------------ 工具

    private File startDir(File initial) {
        File[] candidates = {initial, lastDir, rootLimit};
        for (File c : candidates) {
            File f = normalize(c);
            if (f == null || !f.isDirectory() || !Files.isReadable(f.toPath())) continue;
            if (rootLimit != null && !isInside(f, rootLimit)) continue;
            return f;
        }
        if (rootLimit != null) return rootLimit;
        File[] roots = File.listRoots();
        if (roots != null) {
            for (File r : roots) if (r.isDirectory()) return r;
        }
        return new File(System.getProperty("user.home", "."));
    }

    private static File normalize(File f) {
        if (f == null) return null;
        try {
            return f.getAbsoluteFile().toPath().normalize().toFile();
        } catch (Exception e) {
            return f.getAbsoluteFile();
        }
    }

    private static File parentOf(File f) {
        if (f == null) return null;
        File parent = f.getParentFile();
        return parent == null ? null : normalize(parent);
    }

    private static boolean same(File a, File b) {
        if (a == null || b == null) return false;
        String pa = normalize(a).getAbsolutePath();
        String pb = normalize(b).getAbsolutePath();
        return pa.equalsIgnoreCase(pb);
    }

    private static boolean isInside(File child, File root) {
        if (child == null || root == null) return false;
        if (same(child, root)) return true;
        try {
            String c = child.getCanonicalPath();
            String r = root.getCanonicalPath();
            String sep = File.separator;
            if (!r.endsWith(sep)) r = r + sep;
            return c.regionMatches(true, 0, r, 0, r.length());
        } catch (Exception e) {
            String c = child.getAbsolutePath();
            String r = root.getAbsolutePath();
            if (!r.endsWith(File.separator)) r = r + File.separator;
            return c.toLowerCase(Locale.ROOT).startsWith(r.toLowerCase(Locale.ROOT));
        }
    }

    private static boolean visible(File d) {
        String name = d.getName();
        if (name.startsWith(".")) return false;
        return !name.equalsIgnoreCase("System Volume Information")
                && !name.equalsIgnoreCase("$RECYCLE.BIN")
                && !name.equalsIgnoreCase("node_modules");
    }

    private static int countChildren(File dir) {
        try {
            File[] fs = dir.listFiles(File::isDirectory);
            return fs == null ? 0 : fs.length;
        } catch (Exception e) {
            return 0;
        }
    }

    private static String displayRoot(File root) {
        String path = root.getAbsolutePath();
        String label = path.endsWith(File.separator) ? path.substring(0, path.length() - 1) : path;
        if (label.length() > 3) label = label.substring(label.lastIndexOf(File.separator) + 1);
        try {
            String name = javax.swing.filechooser.FileSystemView.getFileSystemView()
                    .getSystemDisplayName(root);
            if (name != null) {
                name = name.trim();
                // 去掉 “(C:)” 这类后缀，避免出现 “C · OS (C:)”
                int p = name.lastIndexOf('(');
                if (p > 0 && name.endsWith(")")) name = name.substring(0, p).trim();
                String bareName = name.replace(":", "").trim();
                String bareLabel = label.replace(":", "").trim();
                if (!bareName.isEmpty() && !bareName.equalsIgnoreCase(bareLabel)) {
                    return label + " · " + name;
                }
            }
        } catch (Exception ignored) {
        }
        return label;
    }

    // ------------------------------------------------------------ 行组件

    private final class FolderRow extends JComponent {
        private final File dir;
        private final String name;
        private final int childCount;
        private boolean hover;
        private boolean active;

        FolderRow(File dir, int childCount) {
            this.dir = dir;
            this.name = dir.getName().isEmpty() ? dir.getAbsolutePath() : dir.getName();
            this.childCount = childCount;
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(dir.getAbsolutePath());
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
                public void mousePressed(MouseEvent e) {
                    if (e.getButton() != MouseEvent.BUTTON1) return;
                    select(FolderRow.this.dir);
                    if (e.getClickCount() >= 2) navigate(FolderRow.this.dir, null);
                }
            });
        }

        void setActive(boolean a) {
            if (active == a) return;
            active = a;
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(520, ROW_H);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, ROW_H);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            UiKit.aa(g);
            int w = getWidth();
            int h = getHeight();
            if (active || hover) {
                g.setColor(active ? Theme.alpha(Theme.ACCENT, 46) : Theme.alpha(Theme.SURFACE_3, 190));
                g.fill(new RoundRectangle2D.Double(0, 1, w - 1, h - 2, 8, 8));
            }
            Icons.draw(g, "folder", 14, h / 2.0, 19, active ? Theme.ACCENT : Theme.MUTED);
            g.setFont(Theme.font(12.5f, active));
            FontMetrics fm = g.getFontMetrics();
            int tail = childCount > 0 ? 58 : 10;
            g.setColor(active ? Theme.TEXT : Theme.TEXT_2);
            g.drawString(UiKit.ellipsize(fm, name, Math.max(40, w - 46 - tail)), 42,
                    (h - fm.getHeight()) / 2 + fm.getAscent());
            if (childCount > 0) {
                g.setFont(Theme.font(10.5f));
                FontMetrics fm2 = g.getFontMetrics();
                String cnt = childCount + " 项";
                g.setColor(Theme.alpha(Theme.MUTED, 220));
                g.drawString(cnt, w - 12 - fm2.stringWidth(cnt),
                        (h - fm2.getHeight()) / 2 + fm2.getAscent());
            }
            g.dispose();
        }
    }
}
