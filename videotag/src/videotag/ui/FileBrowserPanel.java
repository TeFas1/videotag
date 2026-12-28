package videotag.ui;

import videotag.model.Tag;
import videotag.model.VideoItem;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.text.JTextComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * 文件夹浏览页（类似资源管理器）：大图展示当前目录下的子文件夹与视频文件。
 * 与“文件夹筛选”共用同一套相对路径，因此打标、搜索、排序结果与主列表一致。
 * <p>
 * 两种操作方式：
 * <ul>
 *   <li>方向键在「文件夹磁贴 + 视频卡片」之间移动焦点，回车进入/选中</li>
 *   <li>「打标模式」：底部出现一/二/三级标签面板，←/→ 切换视频、Enter 完成并下一个</li>
 * </ul>
 */
public class FileBrowserPanel extends JPanel {

    /** 打标面板左侧信息栏宽度，以及提示文字的换行宽度。 */
    private static final int TAG_INFO_WIDTH = 190;
    private static final int TAG_MSG_WIDTH = TAG_INFO_WIDTH - 12;

    private final MainFrame app;
    private final JPanel crumbs = UiKit.row(2);
    private final UiKit.ScrollColumn body = UiKit.scrollColumn();
    private final JScrollPane scroll;
    private final JLabel summary = UiKit.label("", 11f, Theme.MUTED);
    private final UiKit.FlatButton up = UiKit.ghost("↑ 上一级").compact();
    private final UiKit.FlatButton tagModeBtn = UiKit.ghost("打标模式").compact();
    private final UiKit.FlatButton folderTagBtn = UiKit.ghost("给此文件夹打标…").compact();
    private String current = "";

    private final List<FolderTile> tiles = new ArrayList<>();
    private final List<VideoCard> cards = new ArrayList<>();
    /** 方向键焦点（磁贴 + 卡片的视觉顺序），-1 表示尚未进入键盘导航。 */
    private int navFocus = -1;

    private boolean tagMode;
    private JPanel tagBar;
    private TagPalette palette;
    private JLabel tagInfo;
    private JLabel tagMsg;
    private final List<VideoItem> tagQueue = new ArrayList<>();
    private int tagIndex = -1;
    /** 防止 setTagIndex → selectVideo → repaintCards 反复触发。 */
    private boolean updating;
    /** 窗口缩放后延迟重排磁贴宽度。 */
    private final javax.swing.Timer widthTimer = new javax.swing.Timer(120, e -> applyWidths());

    public FileBrowserPanel(MainFrame app) {
        super(new BorderLayout());
        this.app = app;
        setOpaque(false);

        JPanel bar = new JPanel(new BorderLayout(10, 0)) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                UiKit.aa(g);
                int w = getWidth();
                int h = getHeight();
                g.setPaint(new GradientPaint(0, 0, Theme.mix(Theme.SURFACE, Theme.BG, 0.28f),
                        0, h, Theme.SURFACE));
                g.fillRect(0, 0, w, h);
                g.setColor(Theme.LINE);
                g.fillRect(0, h - 1, w, 1);
                g.dispose();
            }
        };
        bar.setOpaque(true);
        bar.setBackground(Theme.SURFACE);
        bar.setBorder(BorderFactory.createEmptyBorder(6, 18, 8, 18));

        up.setFont(Theme.font(12f));
        up.addActionListener(e -> navigate(parentOf(current)));

        tagModeBtn.setFont(Theme.font(12f));
        tagModeBtn.setToolTipText("在下方直接点标签给当前视频打标");
        tagModeBtn.addActionListener(e -> setTagMode(!tagMode));

        folderTagBtn.setFont(Theme.font(12f));
        folderTagBtn.setToolTipText("一次给这个文件夹（可选含子文件夹）里的所有视频打标");
        folderTagBtn.addActionListener(e -> app.folderTagFlow(current, true));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(up);
        left.add(Box.createHorizontalStrut(10));
        left.add(crumbs);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(folderTagBtn);
        right.add(tagModeBtn);

        JPanel barTop = new JPanel(new BorderLayout(10, 0));
        barTop.setOpaque(false);
        barTop.add(left, BorderLayout.WEST);
        barTop.add(right, BorderLayout.EAST);
        bar.add(barTop, BorderLayout.NORTH);
        // 统计信息单独一行：窗口很窄时不会和面包屑、按钮挤在一起
        summary.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        bar.add(summary, BorderLayout.SOUTH);
        add(bar, BorderLayout.NORTH);

        body.setBorder(BorderFactory.createEmptyBorder(4, 18, 20, 8));
        body.setAlignmentX(Component.LEFT_ALIGNMENT);
        scroll = UiKit.scroll(body);
        UiKit.middleDragScroll(scroll);
        // 窗口缩放 / 最大化切换后按新的可用宽度重排磁贴（避免右侧一列被裁）
        scroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                widthTimer.restart();
            }
        });
        // 与主列表一致：硬裁剪，卡片/磁贴不会画到上方按钮条
        JPanel clip = UiKit.clipHost(new BorderLayout());
        clip.add(scroll, BorderLayout.CENTER);
        add(clip, BorderLayout.CENTER);

        tagBar = buildTagBar();
        tagBar.setVisible(false);
        add(tagBar, BorderLayout.SOUTH);

        installKeys();
        refresh();
    }

    /** 当前所在目录（相对媒体库根的路径，"" 表示根目录）。 */
    public String currentDir() {
        return current;
    }

    public boolean isTagMode() {
        return tagMode;
    }

    public void navigate(String dir) {
        current = dir == null ? "" : dir;
        refresh();
    }

    /** 重新生成面包屑与内容（数据变化、切换媒体库后调用）。 */
    public void refresh() {
        rebuildCrumbs();
        body.removeAll();
        tiles.clear();
        cards.clear();
        navFocus = -1;

        List<String> folders = app.childFolders(current);
        List<VideoItem> videos = currentFolderVideos();

        int width = cardWidth();
        if (!folders.isEmpty()) {
            body.add(title("文件夹 · " + folders.size()));
            UiKit.WrapPanel wp = wrap();
            for (String f : folders) {
                FolderTile tile = new FolderTile(app, f, nameOf(f), app.folderVideoCount(f), width);
                tiles.add(tile);
                UiKit.middleDrag(tile, scroll);
                wp.add(tile);
            }
            body.add(wp);
            body.add(Box.createVerticalStrut(16));
        }
        if (!videos.isEmpty()) {
            body.add(title("视频 · " + videos.size()));
            UiKit.WrapPanel wp = wrap();
            for (VideoItem v : videos) {
                VideoCard card = new VideoCard(app, v, width);
                cards.add(card);
                wp.add(card);
            }
            body.add(wp);
        }
        if (folders.isEmpty() && videos.isEmpty()) body.add(hint());

        summary.setText(folders.size() + " 个文件夹 · " + videos.size() + " 个视频"
                + (app.scopeVideos().size() > videos.size()
                ? " · 搜索范围内共 " + app.scopeVideos().size() + " 个视频" : ""));
        up.setEnabled(!current.isEmpty());
        body.revalidate();
        body.repaint();
        scroll.getVerticalScrollBar().setValue(0);

        if (tagMode) rebuildTagQueue(app.selectedVideo());
    }

    /** 窗口被放大/还原后调用：按新的可用宽度重排磁贴。 */
    public void onWindowResized() {
        applyWidths();
    }

    /** 当前可用内容宽度（滚动视口宽度减去容器内边距）。 */
    private int usableWidth() {
        int extent = scroll == null ? 0 : scroll.getViewport().getExtentSize().width;
        if (extent <= 0) extent = getWidth();
        if (extent <= 0) extent = app.getWidth() - 420;
        java.awt.Insets in = body.getInsets();
        return extent - (in == null ? 0 : in.left + in.right);
    }

    /** 让每排正好放下「设置里的数量」个磁贴。 */
    private int cardWidth() {
        return app.cardWidthFor(usableWidth() - 32, 16);
    }

    /** 窗口尺寸变化后重算卡片/磁贴宽度并重排（不重建、不重置滚动）。 */
    private void applyWidths() {
        if (cards.isEmpty() && tiles.isEmpty()) return;
        int target = cardWidth();
        boolean changed = false;
        for (FolderTile t : tiles) {
            if (t.cardWidth() != target) {
                t.setCardWidth(target);
                changed = true;
            }
        }
        for (VideoCard c : cards) {
            if (c.cardWidth() != target) {
                c.setCardWidth(target);
                changed = true;
            }
        }
        if (changed) {
            body.revalidate();
            body.repaint();
        }
    }

    /**
     * 选中项变化时只重绘现有卡片/磁贴（不重建、不重置滚动），并让打标栏跟随右侧详情。
     */
    public void repaintCards() {
        for (VideoCard c : cards) c.repaint();
        for (FolderTile t : tiles) t.repaint();
        syncSelection();
    }

    /** 与 {@link #repaintCards()} 同义，供主窗口在选中变化时调用。 */
    public void syncSelection() {
        if (!tagMode || updating || tagQueue.isEmpty()) return;
        VideoItem sel = app.selectedVideo();
        if (sel == null) return;
        int i = tagQueue.indexOf(sel);
        if (i >= 0 && i != tagIndex) setTagIndex(i, false);
    }

    // ------------------------------------------------------------ 打标模式

    private void setTagMode(boolean on) {
        tagMode = on;
        tagModeBtn.setText(on ? "结束打标" : "打标模式");
        tagBar.setVisible(on);
        for (VideoCard c : cards) if (!on) c.setFocusRing(false);
        for (FolderTile t : tiles) if (!on) t.setFocusRing(false);
        if (on) {
            navFocus = -1;
            rebuildTagQueue(app.selectedVideo());
            setTagMsg("点左边的标签即可打标；再次点击取消三级标签");
        } else {
            tagQueue.clear();
            tagIndex = -1;
            if (palette != null) palette.setVideo(null);
            tagMsg.setText("");
        }
        revalidate();
        repaint();
    }

    private JPanel buildTagBar() {
        JPanel bar = new JPanel(new BorderLayout(14, 0)) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                UiKit.aa(g);
                int w = getWidth();
                int h = getHeight();
                g.setPaint(new GradientPaint(0, 0, Theme.SURFACE, 0, h, Theme.mix(Theme.SURFACE, Theme.BG, 0.4f)));
                g.fillRect(0, 0, w, h);
                g.setColor(Theme.LINE);
                g.fillRect(0, 0, w, 1);
                g.dispose();
            }
        };
        bar.setOpaque(true);
        bar.setBackground(Theme.SURFACE);
        bar.setBorder(new javax.swing.border.EmptyBorder(8, 18, 5, 18));
        bar.setPreferredSize(new Dimension(0, 152));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.setPreferredSize(new Dimension(TAG_INFO_WIDTH, 0));
        tagInfo = UiKit.label("", 12f, Theme.TEXT, true);
        tagMsg = UiKit.label("", 10f, Theme.MUTED);
        tagInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        tagMsg.setAlignmentX(Component.LEFT_ALIGNMENT);
        tagMsg.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        info.add(tagInfo);
        info.add(Box.createVerticalStrut(4));
        info.add(tagMsg);
        bar.add(info, BorderLayout.WEST);

        palette = new TagPalette(app, 34);
        palette.setOnChange(() -> {
            VideoItem v = palette.video();
            if (v != null) app.afterTagChange(v);
            updateTagInfoText();
        });
        bar.add(palette, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        actions.setOpaque(false);
        actions.setPreferredSize(new Dimension(150, 0));
        UiKit.FlatButton prev = UiKit.ghost("上一个").compact();
        prev.addActionListener(e -> tagMove(-1));
        UiKit.FlatButton skip = UiKit.ghost("跳过").compact();
        skip.addActionListener(e -> tagMove(1));
        UiKit.FlatButton done = UiKit.primary("完成并下一个").icon("check").compact();
        done.addActionListener(e -> finishAndNext());
        UiKit.FlatButton big = UiKit.ghost("大窗口").compact();
        big.setToolTipText("在大窗口里打标（可看预览、沿用上一个的标签）");
        big.addActionListener(e -> openBigTagWindow());
        UiKit.FlatButton close = UiKit.ghost("关闭").compact();
        close.addActionListener(e -> setTagMode(false));
        actions.add(prev);
        actions.add(skip);
        actions.add(done);
        actions.add(big);
        actions.add(close);
        bar.add(actions, BorderLayout.EAST);

        JLabel hint = UiKit.label("快捷键：← / ↑ 上一个 · → / ↓ 跳过 · Enter 完成并下一个 · Esc 关闭",
                11f, Theme.alpha(Theme.MUTED, 210));
        bar.add(hint, BorderLayout.SOUTH);
        return bar;
    }

    private void rebuildTagQueue(VideoItem prefer) {
        tagQueue.clear();
        tagQueue.addAll(currentFolderVideos());
        if (tagQueue.isEmpty()) {
            tagIndex = -1;
            if (palette != null) palette.setVideo(null);
            tagInfo.setText("这个文件夹没有视频");
            return;
        }
        int i = prefer == null ? -1 : tagQueue.indexOf(prefer);
        if (i < 0) {
            VideoItem sel = app.selectedVideo();
            i = sel == null ? -1 : tagQueue.indexOf(sel);
        }
        setTagIndex(i < 0 ? 0 : i, false);
    }

    private void setTagIndex(int i, boolean select) {
        if (tagQueue.isEmpty()) return;
        tagIndex = Math.max(0, Math.min(tagQueue.size() - 1, i));
        VideoItem v = tagQueue.get(tagIndex);
        if (palette != null) palette.setVideo(v);
        updateTagInfoText();
        if (select) {
            updating = true;
            try {
                app.selectVideo(v);
            } finally {
                updating = false;
            }
        }
    }

    private void updateTagInfoText() {
        if (tagInfo == null) return;
        if (tagQueue.isEmpty() || tagIndex < 0) {
            tagInfo.setText("这个文件夹没有视频");
            return;
        }
        VideoItem v = tagQueue.get(tagIndex);
        tagInfo.setText(v.name() + "  ·  " + (tagIndex + 1) + " / " + tagQueue.size());
        if (tagMsg != null && insideTagMode()) setTagMsg(describeTags(v));
    }

    /** 提示文字自动换行，避免被左侧窄栏截断。 */
    private void setTagMsg(String text) {
        if (tagMsg == null) return;
        if (text == null || text.isEmpty()) {
            tagMsg.setText("");
            return;
        }
        String esc = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\r\n", "\n").replace("\n", "<br>");
        tagMsg.setText("<html><table width='" + TAG_MSG_WIDTH + "'><tr><td>" + esc + "</td></tr></table></html>");
    }

    private boolean insideTagMode() {
        return tagMode;
    }

    private String describeTags(VideoItem v) {
        StringBuilder sb = new StringBuilder("当前：");
        Tag l1 = app.data().tag(v.l1);
        Tag l2 = app.data().tag(v.l2);
        if (l1 != null) sb.append(l1.name).append(' ');
        if (l2 != null) sb.append(l2.name).append(' ');
        if (v.l3 != null) for (String id : v.l3) sb.append(app.data().tagName(id)).append(' ');
        if (sb.length() == "当前：".length()) sb.append("未打标");
        return sb.toString().trim();
    }

    private void tagMove(int delta) {
        if (tagQueue.isEmpty()) return;
        int next = tagIndex + delta;
        if (next < 0) {
            setTagMsg("已经是第一个视频");
            return;
        }
        if (next >= tagQueue.size()) {
            setTagMsg("已经是最后一个视频");
            return;
        }
        setTagIndex(next, true);
    }

    private void finishAndNext() {
        if (tagQueue.isEmpty()) return;
        app.commit();
        if (tagIndex >= tagQueue.size() - 1) {
            setTagMsg("已完成本轮 · 共 " + tagQueue.size() + " 个");
            UiKit.info(app, "已完成本轮", "已经处理到最后一个视频。\n\n本轮共 " + tagQueue.size()
                    + " 个视频，可以点「结束打标」回到浏览。");
            return;
        }
        setTagIndex(tagIndex + 1, true);
    }

    private void openBigTagWindow() {
        if (tagQueue.isEmpty()) {
            UiKit.info(app, "没有可打标的视频", "这个文件夹里没有视频记录。");
            return;
        }
        VideoItem start = tagIndex >= 0 ? tagQueue.get(tagIndex) : tagQueue.get(0);
        QuickTagDialog.open(app, start, new ArrayList<>(tagQueue),
                "文件夹：" + (current.isEmpty() ? "媒体库根目录" : current));
    }

    // ------------------------------------------------------------ 键盘

    private void installKeys() {
        bind("LEFT", () -> {
            if (tagMode) tagMove(-1);
            else moveFocus(-1, 0);
        });
        bind("RIGHT", () -> {
            if (tagMode) tagMove(1);
            else moveFocus(1, 0);
        });
        bind("UP", () -> {
            if (tagMode) tagMove(-1);
            else moveFocus(0, -1);
        });
        bind("DOWN", () -> {
            if (tagMode) tagMove(1);
            else moveFocus(0, 1);
        });
        bind("ENTER", () -> {
            if (tagMode) finishAndNext();
            else activateFocused();
        });
        bind("ESCAPE", () -> {
            if (tagMode) setTagMode(false);
            else clearFocus();
        });
    }

    private void bind(String key, Runnable action) {
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), "fb-" + key);
        getActionMap().put("fb-" + key, new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!isShowing()) return;
                Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                // 输入框里方向键/回车留给输入法、文本编辑和搜索
                if (owner instanceof JTextComponent || owner instanceof JTextField) return;
                action.run();
            }
        });
    }

    private List<JComponent> navItems() {
        List<JComponent> out = new ArrayList<>();
        out.addAll(tiles);
        out.addAll(cards);
        return out;
    }

    /** 按半平面过滤 + 最近距离，在换行的网格里挑出方向键最合理的下一个。 */
    private void moveFocus(int dx, int dy) {
        List<JComponent> items = navItems();
        if (items.isEmpty()) return;
        int target = -1;
        if (navFocus < 0 || navFocus >= items.size()) {
            target = 0;
        } else {
            JComponent cur = items.get(navFocus);
            Point c = centerInBody(cur);
            double best = Double.MAX_VALUE;
            for (int i = 0; i < items.size(); i++) {
                if (i == navFocus) continue;
                JComponent it = items.get(i);
                Point p = centerInBody(it);
                double ddx = p.x - c.x;
                double ddy = p.y - c.y;
                double primary;
                double cross;
                if (dx != 0) {
                    if (ddx * dx <= 0) continue;
                    primary = Math.abs(ddx);
                    cross = Math.abs(ddy);
                } else {
                    if (ddy * dy <= 0) continue;
                    primary = Math.abs(ddy);
                    cross = Math.abs(ddx);
                }
                double score = primary + cross * 2.5;
                if (score < best) {
                    best = score;
                    target = i;
                }
            }
        }
        if (target < 0) return;
        setNavFocus(target);
    }

    private Point centerInBody(JComponent c) {
        return SwingUtilities.convertPoint(c, new Point(Math.max(1, c.getWidth() / 2),
                Math.max(1, c.getHeight() / 2)), body);
    }

    private void setNavFocus(int index) {
        List<JComponent> items = navItems();
        if (index < 0 || index >= items.size()) return;
        for (int i = 0; i < items.size(); i++) {
            JComponent c = items.get(i);
            boolean on = i == index;
            if (c instanceof VideoCard) ((VideoCard) c).setFocusRing(on);
            else if (c instanceof FolderTile) ((FolderTile) c).setFocusRing(on);
        }
        navFocus = index;
        JComponent target = items.get(index);
        Rectangle r = new Rectangle(0, 0, Math.max(1, target.getWidth()), Math.max(1, target.getHeight()));
        target.scrollRectToVisible(r);
    }

    private void clearFocus() {
        for (JComponent c : navItems()) {
            if (c instanceof VideoCard) ((VideoCard) c).setFocusRing(false);
            else if (c instanceof FolderTile) ((FolderTile) c).setFocusRing(false);
        }
        navFocus = -1;
    }

    private void activateFocused() {
        List<JComponent> items = navItems();
        if (navFocus < 0 || navFocus >= items.size()) {
            if (!items.isEmpty()) setNavFocus(0);
            return;
        }
        JComponent c = items.get(navFocus);
        if (c instanceof FolderTile) navigate(((FolderTile) c).dir());
        else if (c instanceof VideoCard) app.selectVideo(((VideoCard) c).video());
    }

    // ------------------------------------------------------------ 内容

    private List<VideoItem> currentFolderVideos() {
        List<VideoItem> out = new ArrayList<>();
        for (VideoItem v : app.scopeVideos()) if (v.dir().equals(current)) out.add(v);
        return out;
    }

    private UiKit.WrapPanel wrap() {
        UiKit.WrapPanel wp = new UiKit.WrapPanel(16, 16);
        wp.setAlignmentX(Component.LEFT_ALIGNMENT);
        wp.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return wp;
    }

    private JComponent title(String text) {
        UiKit.SectionTitle t = new UiKit.SectionTitle(text);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        return t;
    }

    private void rebuildCrumbs() {
        crumbs.removeAll();
        crumbs.add(crumbButton("媒体库", ""));
        String acc = "";
        for (String seg : current.split("/")) {
            if (seg.isEmpty()) continue;
            acc = acc.isEmpty() ? seg : acc + "/" + seg;
            crumbs.add(UiKit.muted("›", 12f));
            crumbs.add(crumbButton(seg, acc));
        }
        crumbs.revalidate();
        crumbs.repaint();
    }

    private JComponent crumbButton(String label, String dir) {
        UiKit.FlatButton b = UiKit.ghost(label).compact();
        b.setFont(Theme.font(12f));
        if (dir.equals(current)) b.setForeground(Theme.TEXT);
        b.addActionListener(e -> navigate(dir));
        return b;
    }

    private JComponent hint() {
        JPanel p = UiKit.column();
        p.setBorder(BorderFactory.createEmptyBorder(60, 10, 10, 10));
        JLabel title = UiKit.label("这个文件夹里没有视频", 15f, Theme.TEXT, true);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel desc = UiKit.muted("换个目录看看，或者先在媒体库里点“刷新”重新扫描。", 12f);
        desc.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(title);
        p.add(Box.createVerticalStrut(8));
        p.add(desc);
        return p;
    }

    private static String parentOf(String dir) {
        int i = dir.lastIndexOf('/');
        return i > 0 ? dir.substring(0, i) : "";
    }

    private static String nameOf(String dir) {
        int i = dir.lastIndexOf('/');
        return i >= 0 ? dir.substring(i + 1) : dir;
    }
}
