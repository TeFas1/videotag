package videotag.ui;

import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;
import videotag.store.DataTransfer;
import videotag.store.LibraryService;
import videotag.store.LibrarySync;
import videotag.store.Scanner;
import videotag.store.Store;
import videotag.store.Thumbs;
import videotag.store.VolumeUtil;

import javax.imageio.ImageIO;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 主窗口。 */
public class MainFrame extends JFrame {

    private final Store store;
    private AppData data;
    private final LibraryService libs;
    private final BackgroundPanel background;
    private final JPanel sidebar;
    private JPanel gridHost;
    private JScrollPane gridScroll;
    private JPanel centerHost;
    private java.awt.CardLayout centerLayout;
    private TagManagePanel tagPage;
    private FileBrowserPanel filePage;
    private boolean manageMode;
    private boolean filesMode;
    private final Inspector inspector;
    private final JLabel statusLeft;
    private final JLabel statusRight;
    private UiKit.DarkField searchField;
    private final Timer searchTimer;
    private final Timer saveTimer;
    private UiKit.FlatButton sortButton;
    private UiKit.FlatButton folderButton;

    private String navKey = "all";
    private String query = "";
    private String folderFilter;
    private String sortMode = "name";
    private VideoItem selected;
    private boolean dirty;
    private boolean maximized;
    private Rectangle restoreBounds;
    private boolean scrollReset;
    /** 同一时刻只允许一个扫描/同步任务。 */
    private boolean scanning;
    /** 上一次扫描检查出的失效文件夹规则数量（用于汇总提示）。 */
    private int expiredRules;
    /** 窗口缩放后延迟重算卡片宽度（拖动窗口时避免疯狂重排）。 */
    private final Timer cardWidthTimer = new Timer(120, e -> applyCardWidths());

    public MainFrame(Store store) {
        super("VideoTag · 视频标签管理器");
        this.store = store;
        Theme.installDefaults();
        this.data = store.load();
        this.libs = new LibraryService(data);
        Thumbs.setCacheDir(Thumbs.defaultCacheDir());
        this.sortMode = data.settings.sortMode == null ? "name" : data.settings.sortMode;
        this.navKey = validNav(data.settings.lastNav);

        setUndecorated(true);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1024, 640));
        try {
            setIconImage(makeIcon());
        } catch (Exception ignored) {
        }

        background = new BackgroundPanel();
        background.load(data.settings.bgImage, data.settings.bgDim);
        background.setLayout(new BorderLayout());
        setContentPane(background);

        background.add(titleBar(), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);

        sidebar = UiKit.column();
        JPanel sideWrap = new JPanel(new BorderLayout());
        sideWrap.setOpaque(false);
        sideWrap.setPreferredSize(new Dimension(238, 0));
        sideWrap.setBorder(new EmptyBorder(0, 16, 0, 8));
        UiKit.RoundedPanel sideCard = new UiKit.RoundedPanel(12, Theme.alpha(Theme.SURFACE, 228), Theme.LINE);
        sideCard.setLayout(new BorderLayout());
        sideCard.setBorder(new EmptyBorder(10, 8, 10, 8));
        JScrollPane sideScroll = UiKit.scroll(sidebar);
        sideCard.add(sideScroll, BorderLayout.CENTER);
        sideWrap.add(sideCard, BorderLayout.CENTER);
        body.add(sideWrap, BorderLayout.WEST);

        body.add(buildCenter(), BorderLayout.CENTER);

        inspector = new Inspector(this);
        body.add(inspector, BorderLayout.EAST);

        background.add(body, BorderLayout.CENTER);

        statusLeft = UiKit.label("", 11f, Theme.MUTED);
        statusRight = UiKit.label("", 11f, Theme.alpha(Theme.MUTED, 220));
        background.add(statusBar(), BorderLayout.SOUTH);

        searchTimer = new Timer(220, e -> {
            query = searchField.getText().trim();
            refreshGrid();
        });
        searchTimer.setRepeats(false);

        saveTimer = new Timer(700, e -> saveNow());
        saveTimer.setRepeats(false);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdown();
            }
        });

        libs.resolveAll();
        Rectangle max = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int w = Math.min(1460, max.width - 60);
        int h = Math.min(920, max.height - 60);
        setBounds(max.x + (max.width - w) / 2, max.y + (max.height - h) / 2, w, h);

        refreshAll();
        // 窗口显示后静默同步一次（可在 设置 → 启动自动同步 关闭）
        syncOnStartup();
    }

    private String validNav(String key) {
        if (key == null || key.isEmpty()) return "all";
        if (key.equals("all") || key.equals("untagged") || key.equals("fav")) return key;
        if (key.startsWith("col:")) return data.collection(key.substring(4)) != null ? key : "all";
        if (key.startsWith("l1:")) return data.tag(key.substring(3)) != null ? key : "all";
        if (key.startsWith("lib:")) return data.library(key.substring(4)) != null ? key : "all";
        return "all";
    }

    private Image makeIcon() {
        BufferedImage img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        UiKit.aa(g);
        Icons.logo(g, 64, 64, 120, new Color(0x05070A), Color.WHITE);
        g.dispose();
        return img;
    }

    // ------------------------------------------------------------ 顶部/底部

    private JComponent titleBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setPreferredSize(new Dimension(0, 48));
        bar.setBorder(new EmptyBorder(0, 18, 0, 10));

        JPanel left = new JPanel(new BorderLayout(10, 0));
        left.setOpaque(false);
        JComponent mark = new JComponent() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                UiKit.aa(g);
                Icons.logo(g, getWidth() / 2.0, getHeight() / 2.0,
                        Math.min(getWidth(), getHeight()) - 1, new Color(0x05070A), Color.WHITE);
                g.dispose();
            }
        };
        mark.setPreferredSize(new Dimension(24, 24));
        JPanel nameBox = new JPanel();
        nameBox.setOpaque(false);
        nameBox.setLayout(new BoxLayout(nameBox, BoxLayout.X_AXIS));
        JLabel title = UiKit.label("VideoTag", 15f, Theme.TEXT, true);
        JLabel sub = UiKit.label("  视频标签管理器", 11f, Theme.MUTED);
        nameBox.add(title);
        nameBox.add(sub);

        JPanel leftWrap = new JPanel();
        leftWrap.setOpaque(false);
        leftWrap.setLayout(new BoxLayout(leftWrap, BoxLayout.X_AXIS));
        leftWrap.add(mark);
        leftWrap.add(Box.createHorizontalStrut(9));
        leftWrap.add(nameBox);
        left.add(leftWrap, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        javax.swing.JButton settings = UiKit.iconButton("gear", "设置 / 媒体库 / 背景图");
        settings.addActionListener(e -> ManageDialogs.showSettings(this, this));
        javax.swing.JButton min = UiKit.iconButton("min", "最小化");
        min.addActionListener(e -> setExtendedState(JFrame.ICONIFIED));
        javax.swing.JButton maxBtn = UiKit.iconButton("max", "最大化 / 还原");
        maxBtn.addActionListener(e -> toggleMax());
        javax.swing.JButton close = UiKit.iconButton("close", "关闭");
        close.addActionListener(e -> shutdown());
        right.add(settings);
        right.add(Box.createHorizontalStrut(6));
        right.add(min);
        right.add(maxBtn);
        right.add(close);
        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);

        makeDraggable(bar);
        return bar;
    }

    private void makeDraggable(JComponent c) {
        MouseAdapter adapter = new MouseAdapter() {
            private Point start;
            private boolean dragging;

            @Override
            public void mousePressed(MouseEvent e) {
                start = e.getPoint();
                dragging = false;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (start == null) return;
                dragging = true;
                Point p = e.getLocationOnScreen();
                setLocation(p.x - start.x, p.y - start.y);
                if (maximized) {
                    maximized = false;
                    if (restoreBounds != null) {
                        int nw = restoreBounds.width;
                        setSize(nw, getHeight());
                    }
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                start = null;
                dragging = false;
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (!dragging && e.getClickCount() == 2) toggleMax();
            }
        };
        c.addMouseListener(adapter);
        c.addMouseMotionListener(adapter);
    }

    private void toggleMax() {
        if (!maximized) {
            restoreBounds = getBounds();
            Rectangle max = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            setBounds(max);
            maximized = true;
        } else {
            if (restoreBounds != null) setBounds(restoreBounds);
            maximized = false;
        }
        // 模式切换后列数会变（窗口 / 最大化各自一套），立刻按新宽度重排一次
        SwingUtilities.invokeLater(() -> {
            revalidate();
            if (filesMode && filePage != null) filePage.onWindowResized();
            else applyCardWidths();
        });
    }

    private JComponent statusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setPreferredSize(new Dimension(0, 34));
        bar.setBorder(new EmptyBorder(0, 20, 6, 8));
        bar.add(statusLeft, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        right.add(statusRight);
        right.add(Box.createHorizontalStrut(10));
        right.add(resizeCorner());
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JComponent resizeCorner() {
        JComponent c = new JComponent() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                UiKit.aa(g);
                g.setColor(Theme.alpha(Theme.MUTED, 140));
                g.setStroke(new BasicStroke(1f));
                for (int i = 0; i < 3; i++) {
                    int d = 4 + i * 4;
                    g.drawLine(getWidth() - d, getHeight() - 1, getWidth() - 1, getHeight() - d);
                }
                g.dispose();
            }
        };
        c.setPreferredSize(new Dimension(16, 16));
        c.setCursor(Cursor.getPredefinedCursor(Cursor.SE_RESIZE_CURSOR));
        MouseAdapter resize = new MouseAdapter() {
            private Point start;
            private Dimension size;

            @Override
            public void mousePressed(MouseEvent e) {
                start = e.getLocationOnScreen();
                size = getSize();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (start == null) return;
                Point p = e.getLocationOnScreen();
                int w = Math.max(getMinimumSize().width, size.width + (p.x - start.x));
                int h = Math.max(getMinimumSize().height, size.height + (p.y - start.y));
                setSize(w, h);
            }
        };
        c.addMouseListener(resize);
        c.addMouseMotionListener(resize);
        return c;
    }

    // ------------------------------------------------------------ 中央区

    private JComponent buildCenter() {
        JPanel gridCard = new JPanel(new BorderLayout());
        gridCard.setOpaque(false);
        gridCard.add(toolbar(), BorderLayout.NORTH);

        gridHost = UiKit.scrollColumn();
        gridHost.setBorder(new EmptyBorder(4, 18, 20, 8));
        gridScroll = UiKit.scroll(gridHost);
        // 窗口缩放 / 最大化切换后，按新的可用宽度重排卡片（否则会沿用旧宽度，右侧一列被裁）
        gridScroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (cardWidthTimer != null) cardWidthTimer.restart();
            }
        });

        // ClipHost：卡片再怎样重绘都不可能越过滚动区，彻底杜绝缩略图压到工具条
        JPanel gridWrap = UiKit.clipHost(new BorderLayout());
        gridWrap.add(gridScroll, BorderLayout.CENTER);
        gridCard.add(gridWrap, BorderLayout.CENTER);

        tagPage = new TagManagePanel(this);
        filePage = new FileBrowserPanel(this);

        centerLayout = new java.awt.CardLayout();
        centerHost = new JPanel(centerLayout);
        centerHost.setOpaque(false);
        centerHost.add(gridCard, "grid");
        centerHost.add(tagPage, "tags");
        centerHost.add(filePage, "files");

        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(centerHost, BorderLayout.CENTER);
        return center;
    }

    /** 打开独立的标签管理页面（不弹窗）。 */
    public void showTagManagerPage() {
        FolderPopup.closeActive();
        manageMode = true;
        filesMode = false;
        if (tagPage != null) tagPage.refresh();
        if (centerLayout != null && centerHost != null) centerLayout.show(centerHost, "tags");
        rebuildSidebar();
    }

    /** 从标签管理页返回视频列表。 */
    public void closeTagManagerPage() {
        manageMode = false;
        filesMode = false;
        if (centerLayout != null && centerHost != null) centerLayout.show(centerHost, "grid");
        rebuildSidebar();
        refreshGrid();
    }

    /** 打开文件夹浏览页（类似资源管理器的大图视图）。 */
    public void showFileBrowserPage() {
        showFileBrowserPage(null);
    }

    /** 进入某个子文件夹：文件页里直接导航，其他页面退化为文件夹筛选。 */
    public void navigateFileFolder(String dir) {
        if (filesMode && filePage != null) filePage.navigate(dir);
        else applyFolderFilter(dir);
    }

    /** 打开文件夹浏览页并定位到指定目录（null 表示当前位置）。 */
    public void showFileBrowserPage(String dir) {
        FolderPopup.closeActive();
        manageMode = false;
        filesMode = true;
        if (filePage != null) {
            if (dir != null) filePage.navigate(dir);
            else filePage.refresh();
        }
        if (centerLayout != null && centerHost != null) centerLayout.show(centerHost, "files");
        rebuildSidebar();
    }

    private JComponent toolbar() {
        // 工具条完全不透底：即使上层重绘异常，也绝不会透出下面卡片的缩略图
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
        bar.setBorder(new EmptyBorder(6, 18, 10, 18));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));

        searchField = new UiKit.DarkField("搜索：文件名 / 标签 / 备注，空格分隔多个关键词");
        searchField.setPreferredSize(new Dimension(360, 34));
        searchField.setMaximumSize(new Dimension(360, 34));
        searchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                searchTimer.restart();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                searchTimer.restart();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                searchTimer.restart();
            }
        });
        left.add(searchField);
        left.add(Box.createHorizontalStrut(8));

        sortButton = UiKit.ghost("排序：文件名").compact();
        sortButton.addActionListener(e -> showSortMenu());
        left.add(sortButton);
        left.add(Box.createHorizontalStrut(6));

        folderButton = UiKit.ghost("文件夹：全部").compact();
        folderButton.setToolTipText("按文件夹筛选（打开某个文件夹后，可在下方逐个打标）");
        folderButton.addActionListener(e -> showFolderMenu());
        left.add(folderButton);
        left.add(Box.createHorizontalStrut(6));

        javax.swing.JButton refresh = UiKit.iconButton("refresh", "刷新当前媒体库（重新扫描文件）");
        refresh.addActionListener(e -> rescanAll());
        left.add(refresh);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        UiKit.FlatButton quick = UiKit.primary("打标模式").icon("tag");
        quick.setToolTipText("打开懒人打标：下方点标签，点完成自动跳到下一个视频");
        quick.addActionListener(e -> openQuickTag(selected));
        right.add(quick);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void showSortMenu() {
        JPopupMenu m = new JPopupMenu();
        UiKit.styleMenu(m);
        String[][] options = {{"name", "文件名"}, {"modified", "修改时间"}, {"size", "文件大小"}, {"added", "添加顺序"}};
        for (String[] o : options) {
            boolean active = o[0].equals(sortMode);
            JMenuItem item = UiKit.menuItem((active ? "● " : "   ") + o[1], () -> {
                sortMode = o[0];
                data.settings.sortMode = sortMode;
                commit();
                updateSortButton();
                refreshGrid();
            });
            m.add(item);
        }
        m.show(sortButton, 0, sortButton.getHeight() + 4);
    }

    private void showFolderMenu() {
        FolderPopup.show(this, folderButton, 0, folderButton.getHeight() + 4);
    }

    // ------------------------------------------------------------ 文件夹

    /** 当前导航范围内、符合搜索条件的视频（忽略文件夹筛选）。 */
    public List<VideoItem> scopeVideos() {
        return filteredList(false);
    }

    public int scopeVideoCount() {
        return scopeVideos().size();
    }

    public String folderFilter() {
        return folderFilter;
    }

    /** 指定目录的直接子文件夹（相对媒体库根目录的路径，按名称排序）。 */
    public List<String> childFolders(String dir) {
        String prefix = dir == null || dir.isEmpty() ? "" : dir + "/";
        java.util.TreeSet<String> out = new java.util.TreeSet<>();
        for (VideoItem v : scopeVideos()) {
            String d = v.dir();
            if (!d.startsWith(prefix)) continue;
            String rest = d.substring(prefix.length());
            if (rest.isEmpty()) continue;
            int i = rest.indexOf('/');
            out.add(prefix + (i >= 0 ? rest.substring(0, i) : rest));
        }
        return new ArrayList<>(out);
    }

    public boolean folderHasChildren(String dir) {
        String prefix = dir == null || dir.isEmpty() ? "" : dir + "/";
        for (VideoItem v : scopeVideos()) {
            String d = v.dir();
            if (!d.startsWith(prefix)) continue;
            if (!d.substring(prefix.length()).isEmpty()) return true;
        }
        return false;
    }

    /** 该文件夹及其所有子目录中的视频数量。 */
    public int folderVideoCount(String dir) {
        if (dir == null || dir.isEmpty()) return scopeVideos().size();
        int n = 0;
        String prefix = dir + "/";
        for (VideoItem v : scopeVideos()) {
            String d = v.dir();
            if (d.equals(dir) || d.startsWith(prefix)) n++;
        }
        return n;
    }

    /** 应用文件夹筛选（null 表示不筛选），并回到列表顶部。 */
    public void applyFolderFilter(String dir) {
        folderFilter = dir == null || dir.isEmpty() ? null : dir;
        updateFolderButton();
        scrollReset = true;
        refreshGrid();
    }

    private void updateFolderButton() {
        if (folderButton == null) return;
        String label = folderFilter == null ? "全部"
                : folderFilter.substring(folderFilter.lastIndexOf('/') + 1);
        folderButton.setText("文件夹：" + label);
        folderButton.setToolTipText(folderFilter == null ? "按文件夹筛选" : folderFilter);
        folderButton.revalidate();
        folderButton.repaint();
    }

    // ------------------------------------------------------------ 文件夹打标 / 规则

    public boolean isFilesMode() {
        return filesMode;
    }

    /** 当前浏览范围内某个文件夹（可选含子文件夹）下的视频。 */
    public List<VideoItem> videosInFolder(String dir, boolean includeSub) {
        List<VideoItem> out = new ArrayList<>();
        if (dir == null || dir.isEmpty()) {
            out.addAll(scopeVideos());
            return out;
        }
        String prefix = dir + "/";
        for (VideoItem v : scopeVideos()) {
            String d = v.dir();
            if (d.equals(dir) || (includeSub && d.startsWith(prefix))) out.add(v);
        }
        return out;
    }

    /** 当前文件夹所属的媒体库（用于拖拽/规则）；无法判断时返回当前导航库。 */
    public String libraryIdForFolder(String dir) {
        List<VideoItem> in = videosInFolder(dir, false);
        if (in.isEmpty()) in = videosInFolder(dir, true);
        if (!in.isEmpty()) return in.get(0).libId;
        return navKey.startsWith("lib:") ? navKey.substring(4) : null;
    }

    /** 批量修改标签后统一刷新（只重建一次，避免逐条重绘）。 */
    public void refreshAfterBulk() {
        if (filesMode && filePage != null) filePage.refresh();
        else refreshGrid();
        if (inspector.video() != null) inspector.rebuild();
        rebuildSidebar();
        updateStatus();
    }

    /** 给一条记录套用标签：一级/二级传 null 表示不修改；三级只增不减。 */
    public void applyTagPatch(VideoItem v, String l1, String l2, java.util.Collection<String> addL3) {
        videotag.store.TagOps.apply(v, l1, l2, addL3);
    }

    /** 批量打标（不做确认，调用方负责）。 */
    public int applyFolderTagsNow(List<VideoItem> list, String l1, String l2, List<String> addL3) {
        return videotag.store.TagOps.applyAll(list, l1, l2, addL3);
    }

    /** 打开「给此文件夹打标」对话框。 */
    public void folderTagFlow(String dir, boolean includeSubDefault) {
        List<VideoItem> list = videosInFolder(dir, true);
        if (list.isEmpty()) {
            UiKit.info(this, "这个文件夹没有视频", "该文件夹（含子文件夹）下没有可打标的视频记录。");
            return;
        }
        FolderTagDialog.open(this, this, dir, includeSubDefault);
    }

    public List<VideoItem> folderTagTargets(String dir, boolean includeSub) {
        return videosInFolder(dir, includeSub);
    }

    /** 记住文件夹标签：每个出现过的媒体库各存一条规则。 */
    public boolean rememberFolderRule(String dir, boolean includeSub, String l1, String l2, List<String> addL3) {
        java.util.Set<String> libs = new java.util.LinkedHashSet<>();
        for (VideoItem v : videosInFolder(dir, true)) libs.add(v.libId);
        if (libs.isEmpty() && navKey.startsWith("lib:")) libs.add(navKey.substring(4));
        if (libs.isEmpty()) return false;
        String key = normDir(dir);
        for (String libId : libs) {
            FolderTagRule r = null;
            for (FolderTagRule o : data.folderRules) {
                if (o.libId.equals(libId) && normDir(o.dir).equalsIgnoreCase(key)) {
                    r = o;
                    break;
                }
            }
            if (r == null) {
                r = new FolderTagRule();
                r.id = AppData.newId();
                r.libId = libId;
                r.dir = key;
                r.createdAt = System.currentTimeMillis();
                data.folderRules.add(r);
            }
            if (l1 != null && !l1.isEmpty()) r.l1 = l1;
            if (l2 != null && !l2.isEmpty()) r.l2 = l2;
            if (addL3 != null) for (String id : addL3) if (!r.l3.contains(id)) r.l3.add(id);
            r.includeSubfolders = includeSub;
            r.expired = false;
        }
        return true;
    }

    /** 文件夹磁贴上展示的规则标签文字（没有规则返回 null）。 */
    public String folderRuleLabel(String dir) {
        String key = normDir(dir);
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
        boolean any = false;
        for (FolderTagRule r : data.folderRules) {
            if (r.expired || !normDir(r.dir).equalsIgnoreCase(key)) continue;
            any = true;
            if (r.l1 != null) names.add(data.tagName(r.l1));
            if (r.l2 != null) names.add(data.tagName(r.l2));
            for (String id : r.l3) names.add(data.tagName(id));
        }
        if (!any) return null;
        StringBuilder sb = new StringBuilder("标签：");
        int i = 0;
        for (String n : names) {
            if (i >= 3) {
                sb.append(" +").append(names.size() - 3);
                break;
            }
            if (i > 0) sb.append(" · ");
            sb.append(n);
            i++;
        }
        return sb.toString();
    }

    public void showFolderTileMenu(String dir, Component invoker, int x, int y) {
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu();
        UiKit.styleMenu(m);
        String name = dir.isEmpty() ? "媒体库根目录" : dir.substring(dir.lastIndexOf('/') + 1);
        m.add(UiKit.menuItem("打开「" + name + "」", () -> {
            if (filesMode && filePage != null) filePage.navigate(dir);
            else applyFolderFilter(dir);
        }));
        m.add(UiKit.menuItem("给此文件夹打标…", () -> folderTagFlow(dir, true)));
        boolean hasRule = false;
        for (FolderTagRule r : data.folderRules) {
            if (normDir(r.dir).equalsIgnoreCase(normDir(dir))) {
                hasRule = true;
                break;
            }
        }
        if (hasRule) {
            m.add(UiKit.menuItem("移除这里的文件夹标签规则", () -> {
                if (!UiKit.confirm(this, "移除规则", "只会停止“以后移入的视频自动套用”，已打好的标签不会变。\n\n继续？", "移除")) return;
                data.folderRules.removeIf(r -> normDir(r.dir).equalsIgnoreCase(normDir(dir)));
                commit();
                rebuildSidebar();
                if (filesMode && filePage != null) filePage.refresh();
                refreshGrid();
            }));
        }
        m.add(menuSeparator());
        m.add(UiKit.menuItem("查看所有文件夹标签规则…", () -> ManageDialogs.showFolderRules(this, this)));
        m.show(invoker, x, y);
    }

    /** 扫描/移动后，对新出现或跨目录移动的记录套用文件夹规则。 */
    private int applyFolderRulesTo(VideoItem v, String oldDir) {
        return videotag.store.TagOps.applyFolderRules(data, v, oldDir);
    }

    /** 库在线时检查规则对应目录是否还存在；不存在（删除/改名）则标记失效。 */
    public int checkFolderRules() {
        int expired = 0;
        for (FolderTagRule r : data.folderRules) {
            if (r.expired) continue;
            Library lib = data.library(r.libId);
            String root = lib == null ? null : libs.root(lib);
            if (root == null) continue;   // 库离线时不判定，避免误伤
            File d = new File(root, r.dir.replace('/', File.separatorChar));
            if (!d.isDirectory()) {
                r.expired = true;
                expired++;
            }
        }
        return expired;
    }

    private String normDir(String dir) {
        return dir == null ? "" : dir.replace('\\', '/').trim();
    }

    // ------------------------------------------------------------ 拖到大类快速打标

    /** 拖一个视频到某个大类：一级/二级替换，三级并入。 */
    public void dropVideosOnCollection(CollectionDef c, List<VideoItem> videos) {
        if (videos == null || videos.isEmpty()) {
            UiKit.info(this, "没有可打标的视频", "这个文件夹里没有视频记录。");
            return;
        }
        List<Tag> l1s = new ArrayList<>();
        List<Tag> l2s = new ArrayList<>();
        List<String> l3 = new ArrayList<>();
        for (String id : c.tagIds) {
            Tag t = data.tag(id);
            if (t == null) continue;
            if (t.level == 1) l1s.add(t);
            else if (t.level == 2) l2s.add(t);
            else l3.add(t.id);
        }
        if (l1s.isEmpty() && l2s.isEmpty() && l3.isEmpty()) {
            UiKit.info(this, "这个大类还没有标签", "请先给大类「" + c.name + "」添加标签条件，再拖视频进来。");
            return;
        }
        Tag l1 = chooseTag(l1s, "选择要套用的一级标签");
        if (l1 == CANCELLED) return;
        Tag l2 = chooseTag(l2s, "选择要套用的二级标签");
        if (l2 == CANCELLED) return;

        int over = 0;
        for (VideoItem v : videos) {
            if (l1 != null && v.l1 != null && !v.l1.equals(l1.id)) over++;
            if (l2 != null && v.l2 != null && !v.l2.equals(l2.id)) over++;
        }
        StringBuilder desc = new StringBuilder();
        if (l1 != null) desc.append("一级=").append(l1.name).append("  ");
        if (l2 != null) desc.append("二级=").append(l2.name).append("  ");
        if (!l3.isEmpty()) {
            desc.append("新增三级=");
            for (String id : l3) desc.append(data.tagName(id)).append(' ');
        }
        String msg = "把 " + videos.size() + " 个视频拖到「" + c.name + "」：\n\n" + desc + "\n"
                + (l3.isEmpty() ? "" : "（原有其他三级标签不会被删除）\n")
                + (over > 0 ? "\n注意：" + over + " 个视频原有的一级/二级标签会被覆盖。\n" : "")
                + "\n是否继续？";
        if (!UiKit.confirm(this, "快速打标", msg, "开始打标")) return;

        int n = applyFolderTagsNow(videos, l1 == null ? null : l1.id, l2 == null ? null : l2.id, l3);
        commit();
        refreshAfterBulk();
        UiKit.info(this, "已完成", "已为 " + n + " 个视频应用大类「" + c.name + "」的标签。");
    }

    /** 拖一个文件夹到大类：作用于该文件夹（含子文件夹）下全部视频。 */
    public void dropFolderOnCollection(CollectionDef c, String dir) {
        dropFolderOnCollection(c, null, dir);
    }

    /** 指定媒体库内的文件夹（同一相对路径在不同库里不会混淆）。 */
    public void dropFolderOnCollection(CollectionDef c, String libId, String dir) {
        List<VideoItem> list = videosInLibraryFolder(libId, dir, true);
        if (list.isEmpty()) {
            UiKit.info(this, "这个文件夹没有视频", "该文件夹（含子文件夹）下没有视频记录。");
            return;
        }
        dropVideosOnCollection(c, list);
    }

    /** 指定媒体库（libId 为 null 时退回当前导航范围）里某个目录的视频。 */
    public List<VideoItem> videosInLibraryFolder(String libId, String dir, boolean includeSub) {
        if (libId == null || libId.isEmpty()) return videosInFolder(dir, includeSub);
        List<VideoItem> out = new ArrayList<>();
        String prefix = dir == null || dir.isEmpty() ? "" : dir + "/";
        for (VideoItem v : data.videos) {
            if (!libId.equals(v.libId)) continue;
            if (dir == null || dir.isEmpty()) {
                out.add(v);
                continue;
            }
            String d = v.dir();
            if (d.equals(dir) || (includeSub && d.startsWith(prefix))) out.add(v);
        }
        return out;
    }

    private static final Tag CANCELLED = new Tag("__cancelled__", "", 0);

    /** 多个候选时让用户挑一个；空列表返回 null（不修改）。 */
    private Tag chooseTag(List<Tag> options, String title) {
        if (options.isEmpty()) return null;
        if (options.size() == 1) return options.get(0);
        final Tag[] result = {null};
        final boolean[] cancelled = {true};
        UiKit.DarkDialog d = new UiKit.DarkDialog(this, title);
        JLabel tip = UiKit.label("这个大类里有多个候选，请选择一个（只影响本次拖拽）：", 11f, Theme.MUTED);
        tip.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 10, 4));
        UiKit.WrapPanel wp = new UiKit.WrapPanel(8, 8);
        wp.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 4, 4, 4));
        for (Tag t : options) {
            wp.add(UiKit.chip(t.name, Theme.L1, false, () -> {
                result[0] = t;
                cancelled[0] = false;
                d.dispose();
            }));
        }
        wp.add(UiKit.chip("不修改", Theme.MUTED, false, () -> {
            result[0] = null;
            cancelled[0] = false;
            d.dispose();
        }));
        UiKit.ScrollColumn col = UiKit.scrollColumn();
        col.add(tip);
        col.add(wp);
        JScrollPane sp = UiKit.scroll(col);
        sp.setPreferredSize(new Dimension(420, 220));
        d.body().add(sp, java.awt.BorderLayout.CENTER);
        UiKit.FlatButton cancel = UiKit.ghost("取消");
        cancel.addActionListener(e -> d.dispose());
        d.buttons(cancel);
        d.showDialog();
        return cancelled[0] ? CANCELLED : result[0];
    }

    // ------------------------------------------------------------ 数据导入 / 导出

    /** 导出全部数据（标签、媒体库、视频记录、大类、文件夹规则）到用户选的文件夹。 */
    public void exportDataFlow() {
        File dir = UiKit.chooseDirectory(this, "选择导出到的文件夹", null);
        if (dir == null) return;
        if (!dir.isDirectory()) {
            UiKit.info(this, "导出失败", "目标不是文件夹：" + dir.getAbsolutePath());
            return;
        }
        String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.ROOT)
                .format(new java.util.Date());
        Path target = new File(dir, "VideoTag-data-" + stamp + ".json").toPath();
        try {
            DataTransfer.exportTo(data, target);
        } catch (Exception ex) {
            UiKit.info(this, "导出失败", String.valueOf(ex.getMessage()));
            return;
        }
        UiKit.info(this, "已导出全部数据",
                "标签、媒体库、视频记录、浏览大类、文件夹标签规则已写入：\n\n" + target
                        + "\n\n换电脑或换 U 盘时，把这个文件拷过去，在「设置 → 导入数据…」里选择"
                        + "「合并进本机」即可恢复；导出文件本身不会被修改。");
    }

    /** 导入数据文件：可选合并或替换（替换前自动备份本机数据）。 */
    public void importDataFlow() {
        File f = UiKit.chooseDataFile(this, "选择要导入的 VideoTag 数据文件");
        if (f == null) return;
        AppData incoming;
        try {
            incoming = DataTransfer.read(f.toPath());
        } catch (Exception ex) {
            UiKit.info(this, "读取失败", "这个文件不是有效的 VideoTag 数据：\n\n" + ex.getMessage());
            return;
        }
        int records = incoming.videos.size() + incoming.libraries.size() + incoming.tags.size();
        if (records == 0 && incoming.collections.isEmpty()) {
            UiKit.info(this, "文件里没有数据", "选中的文件不包含媒体库、视频记录或标签。\n\n" + f.getAbsolutePath());
            return;
        }

        int choice = chooseImportMode(f, incoming);
        if (choice == 0) return;
        if (choice == 2) {
            if (!UiKit.confirm(this, "替换本机数据",
                    "会用导入文件里的 " + incoming.libraries.size() + " 个媒体库、"
                            + incoming.videos.size() + " 条视频记录、"
                            + incoming.tags.size() + " 个标签完全替换本机数据。\n\n"
                            + "本机现有记录会先备份到数据目录（catalog.before-import-*.json），"
                            + "界面设置（背景、排序等）保留。\n\n确定替换吗？", "替换")) {
                return;
            }
            try {
                Path src = store.file();
                if (Files.isRegularFile(src)) {
                    String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT)
                            .format(new java.util.Date());
                    Path bak = src.resolveSibling("catalog.before-import-" + stamp + ".json");
                    Files.copy(src, bak, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception ex) {
                UiKit.info(this, "备份失败", "为安全起见已取消替换：\n\n" + ex.getMessage());
                return;
            }
            DataTransfer.replaceInto(data, incoming);
            data.rebuildIndexes();
            afterDataImport();
            UiKit.info(this, "已替换", "已用导入文件的数据替换本机数据。\n\n"
                    + "· 媒体库 " + incoming.libraries.size() + " 个\n"
                    + "· 视频记录 " + incoming.videos.size() + " 条\n"
                    + "· 标签 " + incoming.tags.size() + " 个\n"
                    + "· 浏览大类 " + incoming.collections.size() + " 个");
            return;
        }

        DataTransfer.Report rep = DataTransfer.mergeInto(data, incoming);
        afterDataImport();
        UiKit.info(this, "合并完成",
                "已把导入文件合并进本机数据：\n\n" + rep.text()
                        + "\n\n本机已有的标签、备注、收藏优先保留；同名大类会合并条件；"
                        + "多出来的大类与文件夹规则一并加入。");
    }

    /** 0=取消 1=合并 2=替换。 */
    private int chooseImportMode(File file, AppData incoming) {
        final int[] result = {0};
        UiKit.DarkDialog d = new UiKit.DarkDialog(this, "导入数据");
        JLabel tip = UiKit.label("导入文件包含：", 12f, Theme.TEXT_2, true);
        JLabel detail = UiKit.html("· 媒体库 " + incoming.libraries.size() + " 个\n"
                + "· 视频记录 " + incoming.videos.size() + " 条\n"
                + "· 标签 " + incoming.tags.size() + " 个\n"
                + "· 浏览大类 " + incoming.collections.size() + " 个\n"
                + "· 文件夹标签规则 " + incoming.folderRules.size() + " 条", 12f, Theme.MUTED, false, 470);
        JLabel fileLabel = UiKit.html(file.getAbsolutePath(), 11f, Theme.alpha(Theme.MUTED, 220), false, 470);
        JLabel hint = UiKit.html("「合并进本机」：推荐。新增的库、标签、记录、大类都会加进来，"
                + "已有记录只补空字段，三级标签取并集，不会丢本机的标签。\n"
                + "「替换本机」：完全按导入文件重建，替换前会自动备份。", 11f, Theme.MUTED, false, 470);

        JPanel box = UiKit.column();
        box.setBorder(new EmptyBorder(6, 4, 4, 4));
        tip.setAlignmentX(Component.LEFT_ALIGNMENT);
        detail.setAlignmentX(Component.LEFT_ALIGNMENT);
        fileLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(tip);
        box.add(Box.createVerticalStrut(6));
        box.add(detail);
        box.add(Box.createVerticalStrut(8));
        box.add(fileLabel);
        box.add(Box.createVerticalStrut(10));
        box.add(hint);
        JScrollPane sp = UiKit.scroll(box);
        sp.setPreferredSize(new Dimension(500, 250));
        d.body().add(sp, BorderLayout.CENTER);

        UiKit.FlatButton cancel = UiKit.ghost("取消");
        cancel.addActionListener(e -> {
            result[0] = 0;
            d.dispose();
        });
        UiKit.FlatButton merge = UiKit.primary("合并进本机");
        merge.addActionListener(e -> {
            result[0] = 1;
            d.dispose();
        });
        UiKit.FlatButton replace = UiKit.ghost("替换本机…");
        replace.addActionListener(e -> {
            result[0] = 2;
            d.dispose();
        });
        d.buttons(cancel, merge, replace);
        d.showDialog();
        return result[0];
    }

    /** 导入数据后：重新定位库、保存并刷新界面。 */
    public void afterDataImport() {
        libs.invalidateAll();
        libs.resolveAll();
        selected = null;
        inspector.setVideo(null);
        commit();
        rebuildSidebar();
        refreshGrid();
        if (filesMode && filePage != null) filePage.refresh();
        updateStatus();
        checkFolderRules();
    }

    private void updateSortButton() {
        String label = sortMode.equals("modified") ? "修改时间"
                : sortMode.equals("size") ? "文件大小"
                : sortMode.equals("added") ? "添加顺序" : "文件名";
        sortButton.setText("排序：" + label);
        sortButton.revalidate();
        sortButton.repaint();
    }

    // ------------------------------------------------------------ 侧栏

    private void rebuildSidebar() {
        sidebar.removeAll();
        sidebar.add(new UiKit.SectionTitle("浏览"));
        sidebar.add(navItem("all", "全部视频", "film", data.videos.size()));
        sidebar.add(navItem("untagged", "未打标", "warn", countUntagged()));
        sidebar.add(navItem("fav", "收藏", "star", countFavorites()));
        sidebar.add(manageNavItem("文件夹浏览", "folder", filesMode, () -> showFileBrowserPage(null)));

        sidebar.add(new UiKit.Spacer(12));
        sidebar.add(new UiKit.SectionTitle("浏览大类"));
        for (CollectionDef c : data.collections) {
            sidebar.add(collectionNavItem(c));
        }
        JPanel addCol = new JPanel(new BorderLayout());
        addCol.setOpaque(false);
        addCol.setBorder(new EmptyBorder(4, 4, 0, 4));
        addCol.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        addCol.setAlignmentX(Component.LEFT_ALIGNMENT);
        UiKit.FlatButton newCol = UiKit.ghost("+ 新建大类").compact();
        newCol.setFont(Theme.font(11f));
        newCol.addActionListener(e -> ManageDialogs.showCollectionEditor(this, this, null));
        addCol.add(newCol, BorderLayout.WEST);
        sidebar.add(addCol);

        sidebar.add(new UiKit.Spacer(12));
        sidebar.add(new UiKit.SectionTitle("一级标签"));
        List<Tag> l1s = data.byLevel(1);
        for (Tag t : l1s) {
            sidebar.add(tagNavItem(t));
        }
        if (l1s.isEmpty()) {
            sidebar.add(UiKit.muted("  暂无一级标签", 11f));
        }

        sidebar.add(new UiKit.Spacer(12));
        sidebar.add(new UiKit.SectionTitle("媒体库"));
        for (Library l : data.libraries) {
            sidebar.add(libNavItem(l));
        }
        JPanel addLib = new JPanel(new BorderLayout());
        addLib.setOpaque(false);
        addLib.setBorder(new EmptyBorder(4, 4, 0, 4));
        addLib.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        addLib.setAlignmentX(Component.LEFT_ALIGNMENT);
        UiKit.FlatButton newLib = UiKit.ghost("+ 添加媒体库").compact();
        newLib.setFont(Theme.font(11f));
        newLib.addActionListener(e -> addLibraryFlow());
        addLib.add(newLib, BorderLayout.WEST);
        sidebar.add(addLib);

        sidebar.add(new UiKit.Spacer(12));
        sidebar.add(new UiKit.SectionTitle("工具"));
        sidebar.add(manageNavItem("标签管理", "tag", manageMode, () -> showTagManagerPage()));
        sidebar.add(manageNavItem("大类管理", "grid", false,
                () -> ManageDialogs.showCollectionManager(this, this)));
        sidebar.add(manageNavItem("媒体库管理", "drive", false,
                () -> ManageDialogs.showLibraryManager(this, this)));
        sidebar.add(manageNavItem("设置 / 背景图", "gear", false,
                () -> ManageDialogs.showSettings(this, this)));

        sidebar.add(Box.createVerticalStrut(10));
        sidebar.revalidate();
        sidebar.repaint();
    }

    private JComponent manageNavItem(String label, String icon, boolean selected, Runnable action) {
        UiKit.NavItem item = new UiKit.NavItem(label, icon, -1, selected, action);
        item.setToolTipText(label);
        return item;
    }

    private JComponent navItem(String key, String label, String icon, int count) {
        boolean active = !filesMode && navKey.equals(key);
        UiKit.NavItem item = new UiKit.NavItem(label, icon, count, active, () -> setNav(key));
        item.setToolTipText(label);
        return item;
    }

    // ------------------------------------------------------------ 侧栏右键菜单

    private JComponent collectionNavItem(CollectionDef c) {
        boolean active = !filesMode && navKey.equals("col:" + c.id);
        UiKit.NavItem item = new UiKit.NavItem(c.name, "grid", countCollection(c), active,
                () -> setNav("col:" + c.id));
        item.setToolTipText(c.name + "（右键：重命名 / 编辑 / 删除；可把视频或文件夹拖到这里打标）");
        item.onContextMenu(e -> showCollectionMenu(c, item, e.getX(), e.getY()));
        // 拖到这里 = 按大类里的标签快速打标
        item.onTagDrop(p -> {
            if (p == null) return;
            if (p.isFolder()) dropFolderOnCollection(c, p.libId, p.dir);
            else dropVideosOnCollection(c, new ArrayList<>(p.videos));
        });
        return item;
    }

    private JComponent tagNavItem(Tag t) {
        boolean active = !filesMode && navKey.equals("l1:" + t.id);
        UiKit.NavItem item = new UiKit.NavItem(t.name, "tag", countTag(t.id), active,
                () -> setNav("l1:" + t.id));
        item.setToolTipText(t.name + "（右键：重命名 / 删除）");
        item.onContextMenu(e -> showTagMenu(t, item, e.getX(), e.getY()));
        return item;
    }

    private JComponent libNavItem(Library l) {
        boolean online = libs.online(l);
        String label = l.name + (online ? "" : "  · 离线");
        boolean active = !filesMode && navKey.equals("lib:" + l.id);
        UiKit.NavItem item = new UiKit.NavItem(label, "drive", data.videosOfLibrary(l.id).size(), active,
                () -> setNav("lib:" + l.id));
        item.setToolTipText(l.name + "（右键：重命名 / 刷新 / 重新定位 / 移除）");
        item.onContextMenu(e -> showLibraryMenu(l, item, e.getX(), e.getY()));
        return item;
    }

    private void showCollectionMenu(CollectionDef c, Component invoker, int x, int y) {
        JPopupMenu m = new JPopupMenu();
        UiKit.styleMenu(m);
        m.add(UiKit.menuItem("重命名…", () -> renameCollection(c)));
        m.add(UiKit.menuItem("编辑筛选条件…", () -> ManageDialogs.showCollectionEditor(this, this, c)));
        m.add(menuSeparator());
        m.add(UiKit.menuItem("删除大类…", () -> deleteCollectionFlow(c)));
        m.show(invoker, x, y);
    }

    private void showTagMenu(Tag t, Component invoker, int x, int y) {
        JPopupMenu m = new JPopupMenu();
        UiKit.styleMenu(m);
        m.add(UiKit.menuItem("重命名…", () -> renameTag(t)));
        m.add(menuSeparator());
        m.add(UiKit.menuItem("删除标签…", () -> deleteTagFlow(t)));
        m.show(invoker, x, y);
    }

    private void showLibraryMenu(Library l, Component invoker, int x, int y) {
        JPopupMenu m = new JPopupMenu();
        UiKit.styleMenu(m);
        m.add(UiKit.menuItem("重命名…", () -> renameLibrary(l)));
        m.add(UiKit.menuItem("刷新这个媒体库", () -> scanInto(l, false)));
        m.add(UiKit.menuItem("重新定位目录…", () -> relocateLibrary(l)));
        m.add(menuSeparator());
        m.add(UiKit.menuItem("移除媒体库…", () -> removeLibrary(l)));
        m.show(invoker, x, y);
    }

    private JComponent menuSeparator() {
        javax.swing.JSeparator sep = new javax.swing.JSeparator();
        sep.setForeground(Theme.LINE);
        sep.setBackground(Theme.SURFACE_2);
        return sep;
    }

    public void renameCollection(CollectionDef c) {
        String name = UiKit.prompt(this, "重命名大类", "大类名称", c.name);
        if (name == null) return;
        name = name.trim();
        if (name.isEmpty()) {
            UiKit.info(this, "名称不能为空", "大类名称不能为空。");
            return;
        }
        for (CollectionDef o : data.collections) {
            if (o != c && o.name.equalsIgnoreCase(name)) {
                UiKit.info(this, "名称重复", "已经有同名大类：" + name);
                return;
            }
        }
        c.name = name;
        commit();
        rebuildSidebar();
        refreshGrid();
        updateStatus();
    }

    public void deleteCollectionFlow(CollectionDef c) {
        if (!UiKit.confirm(this, "删除大类",
                "只会删除这个浏览入口，不会删除视频或标签。\n\n删除「" + c.name + "」？", "删除")) {
            return;
        }
        data.collections.remove(c);
        if (navKey.equals("col:" + c.id)) setNav("all");
        commit();
        rebuildSidebar();
        refreshGrid();
        updateStatus();
    }

    public void renameTag(Tag t) {
        String name = UiKit.prompt(this, "重命名" + (t.level == 1 ? "一级" : t.level == 2 ? "二级" : "三级") + "标签",
                "标签名称", t.name);
        if (name == null) return;
        name = name.trim();
        if (name.isEmpty()) {
            UiKit.info(this, "名称不能为空", "标签名称不能为空。");
            return;
        }
        for (Tag o : data.byLevel(t.level)) {
            if (!o.id.equals(t.id) && o.name.equalsIgnoreCase(name)) {
                UiKit.info(this, "名称重复", "同级已经有同名标签：" + name);
                return;
            }
        }
        t.name = name;
        commit();
        if (manageMode && tagPage != null) tagPage.refresh();
        rebuildSidebar();
        refreshGrid();
        updateStatus();
    }

    /** 删除标签（带二次确认）：同时解除视频与大类中的引用，不动任何视频文件。 */
    public void deleteTagFlow(Tag t) {
        int used = 0;
        for (VideoItem v : data.videos) if (hasTag(v, t.id)) used++;
        String extra = used > 0 ? "\n\n将从 " + used + " 个视频中移除这个标签。" : "";
        if (!UiKit.confirm(this, "删除标签",
                "删除「" + t.name + "」？" + extra + "\n\n不会删除任何视频文件。", "删除")) {
            return;
        }
        deleteTag(t);
        commit();
        if (manageMode && tagPage != null) tagPage.refresh();
        rebuildSidebar();
        refreshGrid();
        updateStatus();
    }

    /** 只做数据清理，不弹确认（标签管理页内联确认后也走这里）。 */
    public void deleteTag(Tag t) {
        for (VideoItem v : data.videos) {
            if (t.id.equals(v.l1)) v.l1 = null;
            if (t.id.equals(v.l2)) v.l2 = null;
            if (v.l3 != null) v.l3.remove(t.id);
        }
        for (CollectionDef c : data.collections) if (c.tagIds != null) c.tagIds.remove(t.id);
        data.removeTag(t.id);
        if (navKey.equals("l1:" + t.id)) {
            navKey = "all";
            data.settings.lastNav = "all";
        }
    }

    public void renameLibrary(Library lib) {
        String name = UiKit.prompt(this, "重命名媒体库", "媒体库名称", lib.name);
        if (name == null) return;
        name = name.trim();
        if (name.isEmpty()) {
            UiKit.info(this, "名称不能为空", "媒体库名称不能为空。");
            return;
        }
        for (Library o : data.libraries) {
            if (o != lib && o.name.equalsIgnoreCase(name)) {
                UiKit.info(this, "名称重复", "已经有同名媒体库：" + name);
                return;
            }
        }
        lib.name = name;
        commit();
        rebuildSidebar();
        refreshGrid();
        updateStatus();
    }

    private int countUntagged() {
        int n = 0;
        for (VideoItem v : data.videos) if (!v.hasAnyTag()) n++;
        return n;
    }

    private int countFavorites() {
        int n = 0;
        for (VideoItem v : data.videos) if (v.favorite) n++;
        return n;
    }

    private int countTag(String tagId) {
        int n = 0;
        for (VideoItem v : data.videos) if (tagId.equals(v.l1)) n++;
        return n;
    }

    private int countCollection(CollectionDef c) {
        int n = 0;
        for (VideoItem v : data.videos) if (matches(v, c)) n++;
        return n;
    }

    public boolean hasTag(VideoItem v, String tagId) {
        return tagId != null && (tagId.equals(v.l1) || tagId.equals(v.l2) || v.l3.contains(tagId));
    }

    private boolean matches(VideoItem v, CollectionDef c) {
        if (c.tagIds == null || c.tagIds.isEmpty()) return true;
        int hit = 0;
        for (String id : c.tagIds) if (hasTag(v, id)) hit++;
        return c.matchAny ? hit > 0 : hit == c.tagIds.size();
    }

    public void setNav(String key) {
        if (key == null) return;
        FolderPopup.closeActive();
        navKey = key;
        data.settings.lastNav = key;
        folderFilter = null;
        selected = null;
        manageMode = false;
        filesMode = false;
        if (centerLayout != null && centerHost != null) centerLayout.show(centerHost, "grid");
        // 点击媒体库时重新检测一次，方便“刚插上硬盘”就直接使用
        if (key.startsWith("lib:")) libs.invalidate(key.substring(4));
        inspector.setVideo(null);
        scrollReset = true;
        commit();
        rebuildSidebar();
        updateFolderButton();
        refreshGrid();
        updateStatus();
    }

    // ------------------------------------------------------------ 列表/网格

    public List<VideoItem> currentList() {
        return filteredList(true);
    }

    /** applyFolder=false 时忽略文件夹筛选（用于生成文件夹候选列表）。 */
    private List<VideoItem> filteredList(boolean applyFolder) {
        List<VideoItem> list = new ArrayList<>();
        CollectionDef col = null;
        if (navKey.startsWith("col:")) col = data.collection(navKey.substring(4));
        String libId = navKey.startsWith("lib:") ? navKey.substring(4) : null;
        String l1Id = navKey.startsWith("l1:") ? navKey.substring(3) : null;

        for (VideoItem v : data.videos) {
            if (col != null && !matches(v, col)) continue;
            if (libId != null && !v.libId.equals(libId)) continue;
            if (l1Id != null && !l1Id.equals(v.l1)) continue;
            if (navKey.equals("untagged") && v.hasAnyTag()) continue;
            if (navKey.equals("fav") && !v.favorite) continue;
            if (applyFolder && folderFilter != null
                    && !(v.dir().equals(folderFilter) || v.dir().startsWith(folderFilter + "/"))) continue;
            if (!matchesQuery(v)) continue;
            list.add(v);
        }

        if (sortMode.equals("modified")) {
            list.sort((a, b) -> Long.compare(b.mtime, a.mtime));
        } else if (sortMode.equals("size")) {
            list.sort((a, b) -> Long.compare(b.size, a.size));
        } else if (sortMode.equals("name")) {
            list.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        }
        return list;
    }

    private boolean matchesQuery(VideoItem v) {
        if (query == null || query.isEmpty()) return true;
        StringBuilder sb = new StringBuilder();
        sb.append(v.name()).append(' ').append(v.rel).append(' ').append(v.note == null ? "" : v.note).append(' ');
        Tag t1 = data.tag(v.l1);
        Tag t2 = data.tag(v.l2);
        if (t1 != null) sb.append(t1.name).append(' ');
        if (t2 != null) sb.append(t2.name).append(' ');
        for (String id : v.l3) {
            Tag t = data.tag(id);
            if (t != null) sb.append(t.name).append(' ');
        }
        String hay = sb.toString().toLowerCase(Locale.ROOT);
        for (String token : query.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (token.isEmpty()) continue;
            // 支持 tag:xxx / l1:xxx / l2:xxx / l3:xxx 精确限定标签
            if (token.startsWith("tag:") || token.startsWith("l1:")
                    || token.startsWith("l2:") || token.startsWith("l3:")) {
                int idx = token.indexOf(':');
                String scope = token.substring(0, idx);
                String text = token.substring(idx + 1);
                if (text.isEmpty()) continue;
                if (!tagScopeMatches(v, scope, text)) return false;
                continue;
            }
            if (!hay.contains(token)) return false;
        }
        return true;
    }

    private boolean tagScopeMatches(VideoItem v, String scope, String text) {
        if (scope.equals("l1")) return tagNameLower(v.l1).contains(text);
        if (scope.equals("l2")) return tagNameLower(v.l2).contains(text);
        if (scope.equals("l3")) {
            for (String id : v.l3) if (tagNameLower(id).contains(text)) return true;
            return false;
        }
        if (tagNameLower(v.l1).contains(text) || tagNameLower(v.l2).contains(text)) return true;
        for (String id : v.l3) if (tagNameLower(id).contains(text)) return true;
        return false;
    }

    private String tagNameLower(String id) {
        return data.tagName(id).toLowerCase(Locale.ROOT);
    }

    public void refreshGrid() {
        if (gridHost == null) return;
        int scrollValue = gridScroll.getVerticalScrollBar().getValue();
        gridHost.removeAll();

        List<VideoItem> list = currentList();
        if (list.isEmpty()) {
            gridHost.add(emptyState());
        } else {
            String groupBy = null;
            if (navKey.startsWith("col:")) {
                CollectionDef c = data.collection(navKey.substring(4));
                if (c != null && c.groupBy != null && !c.groupBy.equals("NONE")) groupBy = c.groupBy;
            }
            int cardWidth = cardWidthFor(gridUsableWidth() - 28, 14);
            if (groupBy == null) {
                UiKit.WrapPanel wp = new UiKit.WrapPanel(14, 14);
                wp.setAlignmentX(Component.LEFT_ALIGNMENT);
                wp.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
                fillCards(wp, list, cardWidth);
                gridHost.add(wp);
            } else {
                Map<String, List<VideoItem>> groups = groupVideos(list, groupBy);
                for (Map.Entry<String, List<VideoItem>> e : groups.entrySet()) {
                    gridHost.add(section(e.getKey(), e.getValue(), cardWidth));
                }
            }
            if (list.size() > MAX_CARDS) {
                JLabel more = UiKit.label("已显示前 " + MAX_CARDS + " / " + list.size()
                        + " 个视频，可用搜索或大类进一步缩小范围", 11f, Theme.MUTED);
                more.setBorder(new EmptyBorder(8, 6, 0, 0));
                gridHost.add(more);
            }
        }
        gridHost.revalidate();
        gridHost.repaint();
        if (scrollReset) {
            scrollReset = false;
            gridScroll.getVerticalScrollBar().setValue(0);
        } else {
            final int restore = scrollValue;
            SwingUtilities.invokeLater(() -> {
                int max = gridScroll.getVerticalScrollBar().getMaximum()
                        - gridScroll.getVerticalScrollBar().getVisibleAmount();
                gridScroll.getVerticalScrollBar().setValue(Math.min(restore, Math.max(0, max)));
            });
        }
        updateStatus();
    }

    private static final int MAX_CARDS = 600;

    // ------------------------------------------------------------ 每排数量 / 卡片宽度

    public boolean isMaximizedWindow() {
        return maximized;
    }

    /** 当前模式（窗口 / 最大化）下希望每排显示几个视频或文件夹。 */
    public int gridColumns() {
        int n = maximized ? data.settings.gridColsMax : data.settings.gridColsWindow;
        return Math.max(1, Math.min(12, n));
    }

    /**
     * 按可用宽度算出卡片宽度，让每排正好放下 {@link #gridColumns()} 个。
     * 宽度仍限制在合理范围（太窄看不清缩略图，太宽一屏放不了几个）。
     */
    public int cardWidthFor(int usableWidth, int gap) {
        if (usableWidth <= 0) return Math.max(170, Math.min(300, data.settings.cardWidth));
        int cols = gridColumns();
        int w = (usableWidth - gap * (cols - 1)) / cols;
        return Math.max(120, Math.min(520, w));
    }

    /** 网格区可用内容宽度（滚动视口宽度减去容器内边距）。 */
    private int gridUsableWidth() {
        int extent = gridScroll == null ? 0 : gridScroll.getViewport().getExtentSize().width;
        if (extent <= 0 && gridHost != null) extent = gridHost.getWidth();
        if (extent <= 0) extent = getWidth() - 420;
        Insets in = gridHost == null ? null : gridHost.getInsets();
        return extent - (in == null ? 0 : in.left + in.right);
    }

    /** 窗口尺寸变化后重算卡片宽度（不重建卡片，缩略图与选中态保持原样）。 */
    public void applyCardWidths() {
        if (gridHost == null || filesMode) return;
        int target = cardWidthFor(gridUsableWidth() - 28, 14);
        List<VideoCard> cards = new ArrayList<>();
        collectCards(gridHost, cards);
        boolean changed = false;
        for (VideoCard c : cards) {
            if (c.cardWidth() != target) {
                c.setCardWidth(target);
                changed = true;
            }
        }
        if (changed) {
            gridHost.revalidate();
            gridHost.repaint();
        }
    }

    /** 设置里改了「每排数量」后立刻重排当前页面。 */
    public void relayoutCards() {
        if (filesMode && filePage != null) filePage.onWindowResized();
        else applyCardWidths();
    }

    private void collectCards(Container root, List<VideoCard> out) {
        if (root == null) return;
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof VideoCard) out.add((VideoCard) c);
            else if (c instanceof Container) collectCards((Container) c, out);
        }
    }

    private void fillCards(UiKit.WrapPanel wp, List<VideoItem> list, int cardWidth) {
        int count = Math.min(list.size(), MAX_CARDS);
        for (int i = 0; i < count; i++) {
            VideoItem v = list.get(i);
            wp.add(new VideoCard(this, v, cardWidth));
        }
    }

    private JComponent section(String title, List<VideoItem> list, int cardWidth) {
        JPanel sec = new JPanel(new BorderLayout());
        sec.setOpaque(false);
        sec.setAlignmentX(Component.LEFT_ALIGNMENT);
        sec.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        sec.setBorder(new EmptyBorder(8, 0, 8, 0));
        JLabel head = UiKit.label(title, 13f, Theme.TEXT_2, true);
        head.setBorder(new EmptyBorder(0, 4, 8, 0));
        sec.add(head, BorderLayout.NORTH);
        UiKit.WrapPanel wp = new UiKit.WrapPanel(14, 14);
        fillCards(wp, list, cardWidth);
        sec.add(wp, BorderLayout.CENTER);
        return sec;
    }

    private Map<String, List<VideoItem>> groupVideos(List<VideoItem> list, String groupBy) {
        int level = groupBy.equals("L1") ? 1 : groupBy.equals("L2") ? 2 : groupBy.equals("L3") ? 3 : 0;
        Map<String, List<VideoItem>> groups = new LinkedHashMap<>();
        for (VideoItem v : list) {
            String key = "未分组";
            if (level == 1 && v.l1 != null) key = data.tagName(v.l1);
            else if (level == 2 && v.l2 != null) {
                Tag t = data.tag(v.l2);
                key = t == null ? "未分组" : (t.group != null && !t.group.isEmpty() ? t.group + " · " + t.name : t.name);
            } else if (level == 3 && v.l3 != null && !v.l3.isEmpty()) {
                key = data.tagName(v.l3.get(0));
            }
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(v);
        }
        return groups;
    }

    private JComponent emptyState() {
        JPanel p = UiKit.column();
        p.setBorder(new EmptyBorder(80, 10, 10, 10));

        JComponent icon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                UiKit.aa(g);
                g.setColor(Theme.alpha(Theme.ACCENT, 26));
                g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16));
                Icons.draw(g, data.libraries.isEmpty() ? "folder" : "film",
                        getWidth() / 2.0, getHeight() / 2.0, 28, Theme.alpha(Theme.ACCENT, 220));
                g.dispose();
            }
        };
        icon.setPreferredSize(new Dimension(56, 56));
        icon.setMaximumSize(new Dimension(56, 56));
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel title = UiKit.label(data.libraries.isEmpty() ? "还没有媒体库" : "这里没有视频", 16f, Theme.TEXT, true);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel desc = UiKit.html(data.libraries.isEmpty()
                        ? "添加一个视频文件夹开始使用。软件只读取文件，不会修改或删除你的视频。"
                        : "换个分类、清空搜索关键词，或者先去打标吧。",
                12f, Theme.MUTED, false, 420);
        desc.setAlignmentX(Component.CENTER_ALIGNMENT);
        UiKit.FlatButton action = UiKit.primary(data.libraries.isEmpty() ? "添加媒体库" : "打开打标模式");
        action.setAlignmentX(Component.CENTER_ALIGNMENT);
        action.addActionListener(e -> {
            if (data.libraries.isEmpty()) addLibraryFlow();
            else openQuickTag(null);
        });
        p.add(icon);
        p.add(Box.createVerticalStrut(14));
        p.add(title);
        p.add(Box.createVerticalStrut(8));
        p.add(desc);
        p.add(Box.createVerticalStrut(18));
        p.add(action);
        return p;
    }

    public Image thumb(VideoItem v, Runnable onReady) {
        File f = libs.file(v);
        Image img = Thumbs.peek(v, f);
        if (img == null && f != null && f.isFile()) {
            Thumbs.request(v, f, i -> SwingUtilities.invokeLater(onReady));
        }
        return img;
    }

    // ------------------------------------------------------------ 选择/标签

    public void selectVideo(VideoItem v) {
        selected = v;
        inspector.setVideo(v);
        // 文件浏览页不能整页重建（会重置滚动位置），只重绘让选中态立即生效
        if (filesMode && filePage != null) filePage.repaintCards();
        else refreshGrid();
    }

    public VideoItem selectedVideo() {
        return selected;
    }

    public void afterTagChange(VideoItem v) {
        commit();
        if (filesMode && filePage != null) filePage.repaintCards();
        else refreshGrid();
        if (inspector.video() == v) inspector.refreshChips();
        rebuildSidebar();
    }

    public void toggleFavorite(VideoItem v) {
        v.favorite = !v.favorite;
        commit();
        if (filesMode && filePage != null) filePage.repaintCards();
        else refreshGrid();
        updateStatus();
    }

    public void addTagDialog(int level, VideoItem assignTo) {
        addTagDialog(this, level, assignTo);
    }

    public void addTagDialog(Window owner, int level, VideoItem assignTo) {
        String lname = level == 1 ? "一级" : level == 2 ? "二级" : "三级";
        String name = UiKit.prompt(owner, "新建" + lname + "标签", lname + "标签名称（例如："
                + (level == 1 ? "电影 / 电视剧 / 舞蹈" : level == 2 ? "作者名 / 剧名" : "中世纪 / 奇幻") + "）", "");
        if (name == null || name.trim().isEmpty()) return;
        name = name.trim();
        for (Tag t : data.byLevel(level)) {
            if (t.name.equalsIgnoreCase(name)) {
                assignTag(assignTo, t);
                return;
            }
        }
        Tag tag = new Tag(AppData.newId(), name, level);
        if (level == 2) {
            String group = UiKit.prompt(owner, "二级标签分组", "分组（如 作者 / 剧名，可留空，用于「作者」大类的分组浏览）", "作者");
            if (group == null) return;
            tag.group = group.trim();
        }
        data.addTag(tag);
        commit();
        if (assignTo != null) assignTag(assignTo, tag);
        rebuildSidebar();
        if (inspector.video() != null) inspector.refreshChips();
        refreshGrid();
    }

    private void assignTag(VideoItem v, Tag t) {
        if (v == null) {
            rebuildSidebar();
            return;
        }
        if (t.level == 1) v.l1 = t.id;
        else if (t.level == 2) v.l2 = t.id;
        else if (!v.hasLevel3(t.id)) v.l3.add(t.id);
        afterTagChange(v);
        if (inspector.video() == v) inspector.rebuild();
    }

    /** 智能匹配：把文件名/文件夹名中出现的标签名自动勾选上。返回匹配数量。 */
    public int autoMatchTags(VideoItem v) {
        String hay = (v.name() + " " + v.dir()).toLowerCase(Locale.ROOT);
        int matched = 0;
        if (v.l1 == null) {
            for (Tag t : data.byLevel(1)) {
                if (t.name.length() >= 2 && hay.contains(t.name.toLowerCase(Locale.ROOT))) {
                    v.l1 = t.id;
                    matched++;
                    break;
                }
            }
        }
        if (v.l2 == null) {
            for (Tag t : data.byLevel(2)) {
                if (t.name.length() >= 2 && hay.contains(t.name.toLowerCase(Locale.ROOT))) {
                    v.l2 = t.id;
                    matched++;
                    break;
                }
            }
        }
        for (Tag t : data.byLevel(3)) {
            if (t.name.length() >= 2 && !v.hasLevel3(t.id) && hay.contains(t.name.toLowerCase(Locale.ROOT))) {
                v.l3.add(t.id);
                matched++;
            }
        }
        if (matched > 0) afterTagChange(v);
        return matched;
    }

    // ------------------------------------------------------------ 文件操作

    public void openVideo(VideoItem v) {
        File f = libs.file(v);
        if (f == null || !f.isFile()) {
            UiKit.info(this, "文件不在线", "找不到视频文件，可能移动硬盘未连接。\n\n"
                    + "标签数据仍然保留，重新插上硬盘后会自动恢复。");
            return;
        }
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(f);
            } else {
                UiKit.info(this, "无法打开", "当前系统不支持直接打开文件。");
            }
        } catch (Exception e) {
            UiKit.info(this, "打开失败", String.valueOf(e.getMessage()));
        }
    }

    /** explorer /select 定位路径白名单：拒绝空值、双引号与控制字符，避免参数拼接歧义。 */
    static boolean isSafeExplorerPath(String path) {
        if (path == null || path.isEmpty()) return false;
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (c == '"' || c < 0x20 || c == 0x7f) return false;
        }
        return true;
    }

    public void showInExplorer(VideoItem v) {
        File f = libs.file(v);
        if (f == null || !f.isFile()) {
            UiKit.info(this, "文件不在线", "找不到视频文件，可能移动硬盘未连接。");
            return;
        }
        try {
            if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
                String path = f.getAbsolutePath();
                if (!isSafeExplorerPath(path)) {
                    UiKit.info(this, "打开失败", "路径包含非法字符，无法在资源管理器中定位。");
                    return;
                }
                new ProcessBuilder("explorer.exe", "/select,\"" + path + "\"").start();
            } else if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(f.getParentFile());
            }
        } catch (Exception e) {
            UiKit.info(this, "打开失败", String.valueOf(e.getMessage()));
        }
    }

    public void showVideoMenu(VideoItem v, Component invoker, int x, int y) {
        JPopupMenu m = new JPopupMenu();
        UiKit.styleMenu(m);
        m.add(UiKit.menuItem("播放", () -> openVideo(v)));
        m.add(UiKit.menuItem("打标（懒人模式）", () -> openQuickTag(v)));
        m.addSeparator();
        m.add(UiKit.menuItem(v.favorite ? "取消收藏" : "加入收藏", () -> toggleFavorite(v)));
        m.add(UiKit.menuItem("智能匹配标签", () -> {
            int n = autoMatchTags(v);
            if (n == 0) UiKit.info(this, "未匹配到标签", "文件名和文件夹名中没有出现任何已有标签名称。");
            if (inspector.video() == v) inspector.rebuild();
        }));
        m.addSeparator();
        m.add(UiKit.menuItem("重命名文件…", () -> renameVideo(v)));
        m.add(UiKit.menuItem("移动到其他文件夹…", () -> moveVideo(v)));
        m.add(UiKit.menuItem("在资源管理器中显示", () -> showInExplorer(v)));
        m.addSeparator();
        m.add(UiKit.menuItem("从库中移除记录（不删除文件）", () -> removeRecord(v)));
        m.show(invoker, x, y);
    }

    public void renameVideo(VideoItem v) {
        File f = libs.file(v);
        if (f == null || !f.isFile()) {
            UiKit.info(this, "文件不在线", "找不到视频文件，可能移动硬盘未连接。\n\n重命名只会修改文件名，不会修改视频内容；"
                    + "但必须先能访问到文件。");
            return;
        }
        String oldName = f.getName();
        String input = UiKit.prompt(this, "重命名视频文件", "新文件名（可省略扩展名，将自动保留 ."
                + v.ext() + "）", oldName);
        if (input == null) return;
        input = input.trim();
        if (input.isEmpty() || input.equals(oldName)) return;
        if (input.contains("/") || input.contains("\\") || input.contains(":") || input.contains("*")
                || input.contains("?") || input.contains("\"") || input.contains("<") || input.contains(">")
                || input.contains("|")) {
            UiKit.info(this, "文件名无效", "文件名不能包含 \\ / : * ? \" < > | 这些字符。");
            return;
        }
        if (!input.toLowerCase(Locale.ROOT).endsWith("." + v.ext()) && input.lastIndexOf('.') < 0) {
            input = input + "." + v.ext();
        }
        File target = new File(f.getParentFile(), input);
        if (target.exists()) {
            UiKit.info(this, "文件名已存在", "目标文件已存在，已取消操作以防覆盖：\n\n" + target.getName());
            return;
        }
        boolean ok = UiKit.confirm(this, "确认重命名",
                "只修改文件名，不会改动视频内容。\n\n原名称：" + oldName + "\n新名称：" + input
                        + "\n\n是否继续？", "重命名");
        if (!ok) return;
        try {
            Files.move(f.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            try {
                Files.move(f.toPath(), target.toPath());
            } catch (Exception e2) {
                UiKit.info(this, "重命名失败", String.valueOf(e2.getMessage()));
                return;
            }
        }
        Library lib = data.library(v.libId);
        File root = lib == null ? null : libs.rootFile(lib);
        if (root != null) {
            try {
                v.rel = VolumeUtil.relative(root, target);
            } catch (Exception ignored) {
            }
        }
        v.mtime = target.lastModified();
        v.size = target.length();
        commit();
        refreshGrid();
        if (inspector.video() == v) inspector.rebuild();
        updateStatus();
    }

    public void moveVideo(VideoItem v) {
        File f = libs.file(v);
        Library lib = data.library(v.libId);
        File root = lib == null ? null : libs.rootFile(lib);
        if (f == null || root == null || !f.isFile()) {
            UiKit.info(this, "文件不在线", "找不到视频文件，可能移动硬盘未连接。");
            return;
        }
        File targetDir = UiKit.chooseDirectory(this, "选择目标文件夹（需在当前媒体库目录内）",
                f.getParentFile(), root);
        if (targetDir == null) return;
        Path rootPath = root.toPath().toAbsolutePath().normalize();
        Path dirPath = targetDir.toPath().toAbsolutePath().normalize();
        if (!dirPath.startsWith(rootPath)) {
            UiKit.info(this, "超出媒体库范围", "为保证标签与文件的对应关系，只能移动到当前媒体库目录内：\n\n"
                    + root.getAbsolutePath());
            return;
        }
        File target = new File(targetDir, f.getName());
        if (target.exists()) {
            UiKit.info(this, "目标已存在同名文件", "已取消操作防止覆盖：\n\n" + target.getAbsolutePath());
            return;
        }
        boolean ok = UiKit.confirm(this, "确认移动文件",
                "只移动文件位置，不会改动视频内容。\n\n文件：" + f.getName()
                        + "\n移动后：\n" + target.getAbsolutePath() + "\n\n是否继续？", "移动");
        if (!ok) return;
        try {
            Files.move(f.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            try {
                Files.move(f.toPath(), target.toPath());
            } catch (Exception e2) {
                UiKit.info(this, "移动失败", String.valueOf(e2.getMessage()));
                return;
            }
        }
        String oldDir = v.dir();
        v.rel = VolumeUtil.relative(root, target);
        v.mtime = target.lastModified();
        int ruled = applyFolderRulesTo(v, oldDir);
        commit();
        refreshAfterBulk();
        if (ruled > 0) {
            UiKit.info(this, "已应用文件夹标签", "目标文件夹设过标签规则，已为「" + v.name() + "」补上对应标签。\n\n"
                    + "原有标签不会被清除，需要调整可直接在详情里改。");
        }
    }

    public void removeRecord(VideoItem v) {
        if (!UiKit.confirm(this, "从库中移除记录",
                "只会删除标签记录，不会删除磁盘上的视频文件。\n\n" + v.name()
                        + "\n\n如果只是暂时找不到硬盘，请不要移除，重新插上后标签会自动恢复。是否继续？", "移除记录")) {
            return;
        }
        data.videos.remove(v);
        if (selected == v) {
            selected = null;
            inspector.setVideo(null);
        }
        commit();
        rebuildSidebar();
        refreshGrid();
    }

    // ------------------------------------------------------------ 媒体库

    public void addLibraryFlow() {
        File dir = UiKit.chooseDirectory(this, "选择视频文件夹（作为媒体库）", null);
        if (dir == null) return;
        if (!dir.isDirectory()) return;
        String name = UiKit.prompt(this, "新建媒体库", "媒体库名称", dir.getName());
        if (name == null) return;
        if (name.trim().isEmpty()) name = dir.getName();
        Library lib = new Library(AppData.newId(), name.trim());
        libs.attach(lib, dir);
        data.libraries.add(lib);
        commit();
        navKey = "lib:" + lib.id;
        data.settings.lastNav = navKey;
        folderFilter = null;
        selected = null;
        inspector.setVideo(null);
        updateFolderButton();
        rebuildSidebar();
        scanInto(lib, true);
    }

    public void rescanAll() {
        scanAll(false);
    }

    /** 启动后静默同步一次：外部移动/删除过的文件在打开软件时自动对齐。 */
    public void syncOnStartup() {
        if (data.settings.autoSyncOnStart) SwingUtilities.invokeLater(() -> scanAll(true));
    }

    /**
     * 扫描并同步**全部在线媒体库**：
     * 移动/改名的记录更新到新位置（标签保留），文件确实消失的记录被清除，新文件才新建记录。
     *
     * @param silent true = 启动时的静默同步（不弹进度窗、不禁用窗口）
     */
    private void scanAll(boolean silent) {
        if (scanning) return;
        // 重新探测所有盘符，兼容“刚插上移动硬盘”的情况
        libs.invalidateAll();
        libs.resolveAll();
        rebuildSidebar();
        refreshGrid();

        final List<Library> targets = new ArrayList<>();
        final List<File> roots = new ArrayList<>();
        for (Library lib : data.libraries) {
            File root = libs.rootFile(lib);
            if (root != null && root.isDirectory()) {
                targets.add(lib);
                roots.add(root);
            }
        }
        if (targets.isEmpty()) {
            if (!silent) {
                UiKit.info(this, "没有可刷新的媒体库", "所有媒体库当前都不在线（移动硬盘未连接）。\n\n"
                        + "标签数据不受影响，重新连接后可直接继续使用。");
            }
            updateStatus();
            return;
        }

        scanning = true;
        final ScanBusy busy = silent ? null : showScanBusy("正在同步 " + targets.size() + " 个媒体库…");
        if (busy != null) {
            setEnabled(false);
            busy.show();
        } else {
            statusLeft.setText("正在同步文件…");
        }

        SwingWorker<List<List<File>>, Integer> worker = new SwingWorker<>() {
            @Override
            protected List<List<File>> doInBackground() {
                List<List<File>> out = new ArrayList<>();
                for (int i = 0; i < roots.size(); i++) {
                    publish(i);
                    out.add(Scanner.scan(roots.get(i)));
                }
                return out;
            }

            @Override
            protected void process(List<Integer> chunks) {
                if (busy == null || chunks.isEmpty()) return;
                busy.setText("正在扫描「" + targets.get(chunks.get(chunks.size() - 1)).name + "」…");
            }

            @Override
            protected void done() {
                List<List<File>> scans;
                try {
                    scans = get();
                } catch (Exception e) {
                    finishScan();
                    if (busy != null) busy.close();
                    if (!silent) UiKit.info(MainFrame.this, "扫描失败", String.valueOf(e.getMessage()));
                    return;
                }
                int added = 0;
                int moved = 0;
                int removed = 0;
                int ruled = 0;
                int totalFiles = 0;
                StringBuilder perLib = new StringBuilder();
                for (int i = 0; i < targets.size(); i++) {
                    Library lib = targets.get(i);
                    List<File> files = scans.get(i);
                    int[] r = syncLibrary(lib, roots.get(i), files);
                    lib.lastScan = System.currentTimeMillis();
                    lib.lastSeen = System.currentTimeMillis();
                    added += r[0];
                    moved += r[1];
                    removed += r[2];
                    ruled += r[3];
                    totalFiles += files.size();
                    if (targets.size() > 1) {
                        perLib.append("· ").append(lib.name)
                                .append("：新增 ").append(r[0])
                                .append(" / 移动 ").append(r[1])
                                .append(" / 清除 ").append(r[2]).append('\n');
                    }
                }
                afterScanCleanup();
                commit();
                rebuildSidebar();
                refreshGrid();
                if (filesMode && filePage != null) filePage.refresh();
                updateStatus();
                finishScan();
                if (busy != null) busy.close();

                if (silent) {
                    if (added + moved + removed > 0) {
                        statusLeft.setText("已自动同步 · " + statusLeft.getText());
                    }
                    return;
                }
                String summary = "共 " + totalFiles + " 个视频文件。\n\n"
                        + "· 新增 " + added + " 个\n"
                        + "· 移动/改名 " + moved + " 个（标签保持不变）\n"
                        + "· 清除 " + removed + " 个文件已不存在的记录"
                        + (ruled > 0 ? "\n· 自动套用文件夹标签 " + ruled + " 个" : "")
                        + (expiredRules > 0 ? "\n· " + expiredRules + " 个文件夹标签规则已失效（目录被改名或删除）" : "")
                        + (perLib.length() > 0 ? "\n\n" + perLib : "");
                UiKit.info(MainFrame.this, "刷新完成", summary);
            }
        };
        worker.execute();
    }

    public void scanInto(Library lib, boolean newLibrary) {
        if (scanning) return;
        File root = libs.rootFile(lib);
        if (root == null) {
            UiKit.info(this, "媒体库不在线", "无法定位媒体库目录，请确认移动硬盘已连接。");
            return;
        }
        scanning = true;
        final ScanBusy busy = showScanBusy("正在扫描「" + lib.name + "」…");
        setEnabled(false);
        busy.show();

        SwingWorker<List<File>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<File> doInBackground() {
                return Scanner.scan(root);
            }

            @Override
            protected void done() {
                List<File> files;
                try {
                    files = get();
                } catch (Exception e) {
                    finishScan();
                    busy.close();
                    UiKit.info(MainFrame.this, "扫描失败", String.valueOf(e.getMessage()));
                    return;
                }
                int[] sync = syncLibrary(lib, root, files);
                int added = sync[0];
                int moved = sync[1];
                int removed = sync[2];
                int ruled = sync[3];
                lib.lastScan = System.currentTimeMillis();
                lib.lastSeen = System.currentTimeMillis();
                afterScanCleanup();
                commit();
                rebuildSidebar();
                refreshGrid();
                if (filesMode && filePage != null) filePage.refresh();
                updateStatus();
                finishScan();
                busy.close();
                String extra = (ruled > 0 ? "\n· 自动套用文件夹标签 " + ruled + " 个" : "")
                        + (expiredRules > 0 ? "\n· " + expiredRules + " 个文件夹标签规则已失效（目录被改名或删除）" : "");
                if (newLibrary) {
                    if (added == 0) {
                        UiKit.info(MainFrame.this, "扫描完成", "这个文件夹里没有找到视频文件。\n\n支持格式："
                                + "mp4 / mkv / avi / mov / wmv / flv / webm / m4v …");
                    } else {
                        UiKit.info(MainFrame.this, "扫描完成", "新增 " + added + " 个视频。\n\n"
                                + "下一步：点击顶部「打标模式」，用下方标签面板一个个点选即可，"
                                + "点「完成并下一个」会自动跳到下一个视频。" + extra);
                    }
                } else {
                    UiKit.info(MainFrame.this, "刷新完成",
                            "共 " + files.size() + " 个视频文件。\n\n"
                                    + "· 新增 " + added + " 个\n"
                                    + "· 移动/改名 " + moved + " 个（标签保持不变）\n"
                                    + "· 清除 " + removed + " 个文件已不存在的记录" + extra);
                }
            }
        };
        worker.execute();
    }

    private void finishScan() {
        scanning = false;
        setEnabled(true);
        toFront();
    }

    /**
     * 扫描/同步结束后的收尾：清理已失效的选中项、导航与大类、文件夹筛选，
     * 避免“文件已经移走但界面还停在旧位置”的错觉。
     */
    private void afterScanCleanup() {
        if (selected != null && !data.videos.contains(selected)) {
            selected = null;
            inspector.setVideo(null);
        }
        String fixed = validNav(navKey);
        if (!fixed.equals(navKey)) {
            navKey = fixed;
            data.settings.lastNav = fixed;
        }
        if (folderFilter != null && folderVideoCount(folderFilter) == 0) {
            folderFilter = null;
            updateFolderButton();
        }
        // 目录被改名/删除后，对应的文件夹标签规则自动失效（已打上的标签不受影响）
        expiredRules = 0;
        expiredRules = checkFolderRules();
    }

    private ScanBusy showScanBusy(String text) {
        JDialog d = new JDialog(this, false);
        d.setUndecorated(true);
        try {
            d.setBackground(new Color(0, 0, 0, 0));
        } catch (Exception ignored) {
        }
        UiKit.RoundedPanel box = new UiKit.RoundedPanel(12, Theme.SURFACE_2, Theme.LINE_HI);
        box.setLayout(new BorderLayout(0, 10));
        box.setBorder(new EmptyBorder(18, 22, 18, 22));
        JLabel label = UiKit.label(text, 13f, Theme.TEXT);
        box.add(label, BorderLayout.NORTH);
        JProgressBar pb = new JProgressBar();
        pb.setIndeterminate(true);
        pb.setBorderPainted(false);
        pb.setBackground(Theme.SURFACE_3);
        pb.setForeground(Theme.ACCENT);
        pb.setPreferredSize(new Dimension(320, 6));
        box.add(pb, BorderLayout.CENTER);
        box.add(UiKit.label("只读取文件名，不会修改任何视频文件", 10f, Theme.MUTED), BorderLayout.SOUTH);
        d.setContentPane(box);
        d.pack();
        d.setLocationRelativeTo(this);
        d.setAlwaysOnTop(true);
        d.setFocusableWindowState(false);
        return new ScanBusy(d, label);
    }

    /** 扫描进度小窗。 */
    private static final class ScanBusy {
        private final JDialog dialog;
        private final JLabel label;

        ScanBusy(JDialog dialog, JLabel label) {
            this.dialog = dialog;
            this.label = label;
        }

        void setText(String text) {
            label.setText(text);
        }

        void show() {
            dialog.setVisible(true);
        }

        void close() {
            dialog.dispose();
        }
    }

    /**
     * 把扫描结果与库内记录对齐，返回 {新增, 移动/改名, 删除, 自动套用规则的记录数}。
     * <p>
     * 移动识别按分级指纹（路径 → 文件名+大小 → 大小+修改时间 → 唯一文件名 → 唯一大小）：
     * 文件被挪到别的子目录（甚至别的媒体库）时仍然复用原记录，标签、备注、收藏全部保留。
     * 新出现或跨目录移动的记录会在这里套用文件夹标签规则。
     */
    private int[] syncLibrary(Library lib, File root, List<File> files) {
        int[] ruled = {0};
        int[] r = LibrarySync.apply(data, lib, root, files, (other, v) -> {
            if (!libs.online(other)) return false;
            File f = libs.file(v);
            return f == null || !f.isFile();
        }, (v, oldDir) -> {
            if (applyFolderRulesTo(v, oldDir) > 0) ruled[0]++;
        });
        return new int[]{r[0], r[1], r[2], ruled[0]};
    }

    public void relocateLibrary(Library lib) {
        File dir = UiKit.chooseDirectory(this, "重新定位媒体库目录", lib.rootPath == null ? null : new File(lib.rootPath));
        if (dir == null) return;
        libs.relocate(lib, dir);
        commit();
        scanInto(lib, false);
    }

    public void removeLibrary(Library lib) {
        if (!UiKit.confirm(this, "移除媒体库",
                "会同时移除该媒体库下的 " + data.videosOfLibrary(lib.id).size()
                        + " 条标签记录，但不会删除任何视频文件。\n\n确定要移除「" + lib.name + "」吗？", "移除")) {
            return;
        }
        data.videos.removeIf(v -> v.libId.equals(lib.id));
        data.libraries.remove(lib);
        libs.invalidate(lib.id);
        if (navKey.equals("lib:" + lib.id)) navKey = "all";
        selected = null;
        inspector.setVideo(null);
        commit();
        rebuildSidebar();
        refreshGrid();
    }

    // ------------------------------------------------------------ 其它

    public void openQuickTag(VideoItem start) {
        QuickTagDialog.open(this, start);
    }

    public void applyBackground() {
        background.load(data.settings.bgImage, data.settings.bgDim);
    }

    public void refreshAll() {
        updateSortButton();
        updateFolderButton();
        rebuildSidebar();
        refreshGrid();
        if (filesMode && filePage != null) filePage.refresh();
        updateStatus();
    }

    public void updateStatus() {
        if (statusLeft == null) return;
        int total = data.videos.size();
        int tagged = 0;
        int offline = 0;
        for (VideoItem v : data.videos) {
            if (v.hasAnyTag()) tagged++;
            Library lib = data.library(v.libId);
            if (lib == null || libs.root(lib) == null) offline++;
        }
        int untagged = total - tagged;
        String libInfo = data.libraries.size() + " 个媒体库";
        statusLeft.setText("共 " + total + " 个视频 · 已打标 " + tagged + " · 未打标 " + untagged
                + (offline > 0 ? " · 离线 " + offline : "") + " · " + libInfo);

        StringBuilder sb = new StringBuilder();
        sb.append(dirty ? "保存中…" : "已保存");
        sb.append("  ·  数据: ").append(store.file());
        if (!Thumbs.hasFfmpeg()) sb.append("  ·  缩略图: 需 ffmpeg");
        statusRight.setText(sb.toString());
        statusRight.setToolTipText(store.file().toString());
    }

    public void commit() {
        dirty = true;
        saveTimer.restart();
        updateStatus();
    }

    public void saveNow() {
        try {
            store.save(data);
            dirty = false;
        } catch (Exception e) {
            UiKit.info(this, "保存失败", "无法写入数据文件：\n" + store.file() + "\n\n" + e.getMessage());
        }
        updateStatus();
    }

    private void shutdown() {
        saveTimer.stop();
        saveNow();
        dispose();
        System.exit(0);
    }

    public AppData data() {
        return data;
    }

    public LibraryService libs() {
        return libs;
    }

    public Store store() {
        return store;
    }

    public String navKey() {
        return navKey;
    }
}
