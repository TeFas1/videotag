package videotag.ui;

import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 懒人打标模式：
 * 左侧点一个视频 → 下方点标签 → 点「完成并下一个」自动跳到下一个视频。
 */
public class QuickTagDialog extends JDialog {

    private final MainFrame app;
    private final List<VideoItem> queue = new ArrayList<>();
    private final String subtitle;
    private int index;
    private VideoItem current;

    private final JPanel queuePanel = UiKit.column();
    private final JScrollPane queueScroll;
    private final JLabel titleLabel = UiKit.label("", 16f, Theme.TEXT, true);
    private final JLabel pathLabel = UiKit.label("", 11f, Theme.MUTED);
    private final JLabel metaLabel = UiKit.label("", 11f, Theme.MUTED);
    private final JLabel progressLabel = UiKit.label("", 12f, Theme.MUTED);
    private final JLabel hintLabel = UiKit.label("", 11f, Theme.MUTED);
    private final UiKit.WrapPanel assignedPanel = new UiKit.WrapPanel(6, 6);
    private TagPalette palette;
    private Preview preview;

    public static void open(MainFrame app, VideoItem start) {
        List<VideoItem> list = app.currentList();
        if (list.isEmpty()) {
            UiKit.info(app, "没有可打标的视频", "当前列表为空。请先在主界面选择一个媒体库，或清空搜索条件。");
            return;
        }
        new QuickTagDialog(app, start, list, null).setVisible(true);
    }

    /**
     * 从文件浏览页/文件夹批量入口打开：队列限定为给定的一组视频。
     *
     * @param subtitle 头部副标题（如「文件夹：子目录」），可为 null
     */
    public static void open(MainFrame app, VideoItem start, List<VideoItem> queue, String subtitle) {
        if (queue == null || queue.isEmpty()) {
            UiKit.info(app, "没有可打标的视频", "这个范围里没有视频记录。");
            return;
        }
        new QuickTagDialog(app, start, new ArrayList<>(queue), subtitle).setVisible(true);
    }

    private QuickTagDialog(MainFrame app, VideoItem start, List<VideoItem> list, String subtitle) {
        super(app, "打标模式", ModalityType.APPLICATION_MODAL);
        this.app = app;
        this.subtitle = subtitle;
        setUndecorated(true);
        // 同样不使用逐像素透明窗口，避免输入法/刷新异常
        setBackground(Theme.SURFACE);
        setAutoRequestFocus(true);

        queue.addAll(list);
        index = Math.max(0, queue.indexOf(start));
        current = queue.get(index);

        Rectangle max = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int w = Math.min(1220, max.width - 80);
        int h = Math.min(820, max.height - 80);

        UiKit.RoundedPanel root = new UiKit.RoundedPanel(14, Theme.alpha(Theme.SURFACE, 250), Theme.LINE_HI);
        root.setLayout(new BorderLayout());
        root.setBorder(new EmptyBorder(1, 1, 1, 1));
        setContentPane(root);

        root.add(header(), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(14, 0));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(4, 16, 16, 16));

        // 左侧队列
        UiKit.RoundedPanel queueCard = new UiKit.RoundedPanel(10, Theme.alpha(Theme.SURFACE_2, 200), Theme.LINE);
        queueCard.setLayout(new BorderLayout());
        queueCard.setBorder(new EmptyBorder(10, 8, 10, 8));
        queueCard.setPreferredSize(new Dimension(248, 0));
        JLabel qTitle = UiKit.label("视频队列", 12f, Theme.TEXT_2, true);
        qTitle.setBorder(new EmptyBorder(0, 6, 8, 0));
        queueCard.add(qTitle, BorderLayout.NORTH);
        queueScroll = UiKit.scroll(queuePanel);
        queuePanel.setBorder(new EmptyBorder(0, 0, 0, 2));
        queueCard.add(queueScroll, BorderLayout.CENTER);
        body.add(queueCard, BorderLayout.WEST);

        // 中间：当前视频 + 预览 + 标签面板
        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(infoPanel(), BorderLayout.NORTH);

        preview = new Preview();
        preview.setBorder(new EmptyBorder(0, 0, 0, 0));
        JPanel previewWrap = new JPanel(new BorderLayout());
        previewWrap.setOpaque(false);
        previewWrap.add(preview, BorderLayout.CENTER);
        center.add(previewWrap, BorderLayout.CENTER);

        UiKit.RoundedPanel paletteCard = new UiKit.RoundedPanel(10, Theme.alpha(Theme.SURFACE_2, 210), Theme.LINE);
        paletteCard.setLayout(new BorderLayout());
        paletteCard.setBorder(new EmptyBorder(10, 14, 10, 14));
        palette = new TagPalette(app, 44);
        palette.setOnChange(() -> {
            app.commit();
            refreshCurrent();
            hintLabel.setText("已记录：" + describeTags(current));
        });
        paletteCard.add(palette, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 0));
        south.setOpaque(false);
        south.add(paletteCard, BorderLayout.CENTER);
        south.add(actions(), BorderLayout.SOUTH);
        center.add(south, BorderLayout.SOUTH);
        body.add(center, BorderLayout.CENTER);
        root.add(body, BorderLayout.CENTER);

        setSize(w, h);
        setLocationRelativeTo(app);
        installKeys();
        setIndex(index);
    }

    private JComponent header() {
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(new EmptyBorder(14, 20, 10, 12));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(UiKit.label("打标模式", 15f, Theme.TEXT, true));
        left.add(Box.createHorizontalStrut(12));
        hintLabel.setText((subtitle == null || subtitle.isEmpty() ? "" : subtitle + " · ")
                + "点下方标签 → 点「完成并下一个」自动跳到下一个视频");
        left.add(hintLabel);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        right.add(progressLabel);
        right.add(Box.createHorizontalStrut(10));
        javax.swing.JButton close = UiKit.iconButton("close", "关闭");
        close.addActionListener(e -> closeDialog());
        right.add(close);
        head.add(left, BorderLayout.WEST);
        head.add(right, BorderLayout.EAST);

        MouseAdapter dragger = new MouseAdapter() {
            private Point start;

            @Override
            public void mousePressed(MouseEvent e) {
                start = e.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (start != null) {
                    Point p = e.getLocationOnScreen();
                    setLocation(p.x - start.x, p.y - start.y);
                }
            }
        };
        head.addMouseListener(dragger);
        head.addMouseMotionListener(dragger);
        return head;
    }

    private JComponent infoPanel() {
        UiKit.RoundedPanel card = new UiKit.RoundedPanel(10, Theme.alpha(Theme.SURFACE_2, 210), Theme.LINE);
        card.setLayout(new BorderLayout(12, 0));
        card.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        pathLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        metaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        assignedPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        text.add(titleLabel);
        text.add(Box.createVerticalStrut(4));
        text.add(pathLabel);
        text.add(Box.createVerticalStrut(4));
        text.add(metaLabel);
        text.add(Box.createVerticalStrut(10));

        JLabel assignedTitle = UiKit.label("当前标签（点击可移除）", 11f, Theme.MUTED);
        assignedTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(assignedTitle);
        text.add(Box.createVerticalStrut(6));
        text.add(assignedPanel);

        card.add(text, BorderLayout.CENTER);

        JPanel side = new JPanel();
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        UiKit.FlatButton play = UiKit.primary("播放").icon("play").compact();
        play.setAlignmentX(Component.LEFT_ALIGNMENT);
        play.addActionListener(e -> app.openVideo(current));
        UiKit.FlatButton smart = UiKit.subtle("智能匹配").icon("star").compact();
        smart.setAlignmentX(Component.LEFT_ALIGNMENT);
        smart.setToolTipText("用文件名/文件夹名自动匹配已有标签");
        smart.addActionListener(e -> {
            int n = app.autoMatchTags(current);
            refreshCurrent();
            hintLabel.setText(n > 0 ? "已自动匹配 " + n + " 个标签" : "没有匹配到标签，试试手动点选");
        });
        UiKit.FlatButton copy = UiKit.subtle("沿用上一个").icon("refresh").compact();
        copy.setAlignmentX(Component.LEFT_ALIGNMENT);
        copy.setToolTipText("复制队列中上一个视频的标签");
        copy.addActionListener(e -> copyPrevious());
        UiKit.FlatButton clear = UiKit.ghost("清空").compact();
        clear.setAlignmentX(Component.LEFT_ALIGNMENT);
        clear.addActionListener(e -> {
            current.clearTags();
            app.commit();
            refreshCurrent();
            hintLabel.setText("已清空该视频标签");
        });
        side.add(play);
        side.add(Box.createVerticalStrut(6));
        side.add(smart);
        side.add(Box.createVerticalStrut(6));
        side.add(copy);
        side.add(Box.createVerticalStrut(6));
        side.add(clear);
        card.add(side, BorderLayout.EAST);
        return card;
    }

    private JComponent actions() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(10, 2, 0, 2));

        JLabel tip = UiKit.label("快捷键：← / ↑ 上一个 · → / ↓ 跳过 · Enter 完成并下一个 · Esc 关闭",
                11f, Theme.alpha(Theme.MUTED, 210));
        bar.add(tip, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        UiKit.FlatButton prev = UiKit.ghost("上一个").compact();
        prev.addActionListener(e -> move(-1));
        UiKit.FlatButton skip = UiKit.ghost("跳过").compact();
        skip.addActionListener(e -> move(1));
        UiKit.FlatButton done = UiKit.primary("完成并下一个").icon("check");
        done.addActionListener(e -> finishAndNext());
        UiKit.FlatButton close = UiKit.ghost("关闭").compact();
        close.addActionListener(e -> closeDialog());
        right.add(prev);
        right.add(skip);
        right.add(done);
        right.add(close);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void installKeys() {
        JComponent root = (JComponent) getContentPane();
        bind(root, "UP", () -> move(-1));
        bind(root, "LEFT", () -> move(-1));
        bind(root, "DOWN", () -> move(1));
        bind(root, "RIGHT", () -> move(1));
        bind(root, "ESCAPE", this::closeDialog);
        bind(root, "ENTER", this::finishAndNext);
    }

    private void bind(JComponent root, String key, Runnable action) {
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(key), "act-" + key);
        root.getActionMap().put("act-" + key, new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                if (owner instanceof JTextField) return;
                action.run();
            }
        });
    }

    private void setIndex(int i) {
        if (queue.isEmpty()) return;
        index = Math.max(0, Math.min(queue.size() - 1, i));
        current = queue.get(index);
        refreshCurrent();
        refreshQueue();
    }

    private void move(int delta) {
        setIndex(index + delta);
    }

    private void finishAndNext() {
        if (current == null) return;
        app.commit();
        if (index >= queue.size() - 1) {
            refreshQueue();
            progressLabel.setText("已完成本轮 · 共 " + queue.size() + " 个");
            UiKit.info(this, "已完成", "已经处理到队列最后一个视频。\n\n本轮共 " + queue.size() + " 个视频。");
            return;
        }
        setIndex(index + 1);
    }

    private void copyPrevious() {
        int prev = index - 1;
        if (prev < 0) {
            hintLabel.setText("没有可沿用的上一个视频");
            return;
        }
        VideoItem src = queue.get(prev);
        current.l1 = src.l1;
        current.l2 = src.l2;
        current.l3 = new ArrayList<>(src.l3);
        app.commit();
        refreshCurrent();
        hintLabel.setText("已沿用上一个视频的标签");
    }

    private void closeDialog() {
        app.commit();
        dispose();
        app.refreshAll();
    }

    private void refreshCurrent() {
        if (current == null) return;
        titleLabel.setText(current.name());
        Library lib = app.data().library(current.libId);
        pathLabel.setText("库：" + (lib == null ? "未知" : lib.name) + " / " + current.dir());
        boolean online = app.libs().online(current);
        metaLabel.setText((online ? "在线" : "文件离线（标签仍可编辑）") + " · "
                + Inspector.humanSize(current.size) + " · " + current.ext().toUpperCase());
        metaLabel.setForeground(online ? Theme.MUTED : Theme.WARN);
        progressLabel.setText((index + 1) + " / " + queue.size());

        assignedPanel.removeAll();
        Tag l1 = app.data().tag(current.l1);
        Tag l2 = app.data().tag(current.l2);
        if (l1 != null) {
            assignedPanel.add(UiKit.chip(l1.name, Theme.L1, true, () -> {
                current.l1 = null;
                app.commit();
                refreshCurrent();
            }));
        }
        if (l2 != null) {
            assignedPanel.add(UiKit.chip(l2.name, Theme.L2, true, () -> {
                current.l2 = null;
                app.commit();
                refreshCurrent();
            }));
        }
        for (String id : new ArrayList<>(current.l3)) {
            Tag t = app.data().tag(id);
            if (t == null) continue;
            assignedPanel.add(UiKit.chip(t.name, Theme.L3, true, () -> {
                current.l3.remove(id);
                app.commit();
                refreshCurrent();
            }));
        }
        if (assignedPanel.getComponentCount() == 0) {
            assignedPanel.add(UiKit.label("未打标", 11f, Theme.alpha(Theme.MUTED, 210)));
        }
        assignedPanel.revalidate();
        assignedPanel.repaint();

        if (palette != null) palette.setVideo(current);
        queuePanel.revalidate();
        if (preview != null) preview.repaint();
    }

    private String describeTags(VideoItem v) {
        StringBuilder sb = new StringBuilder();
        Tag l1 = app.data().tag(v.l1);
        Tag l2 = app.data().tag(v.l2);
        if (l1 != null) sb.append(l1.name).append(' ');
        if (l2 != null) sb.append(l2.name).append(' ');
        for (String id : v.l3) sb.append(app.data().tagName(id)).append(' ');
        return sb.length() == 0 ? "未打标" : sb.toString().trim();
    }

    private void refreshQueue() {
        queuePanel.removeAll();
        for (int i = 0; i < queue.size(); i++) {
            queuePanel.add(new QueueRow(i, queue.get(i), i == index));
        }
        queuePanel.revalidate();
        queuePanel.repaint();
        if (index >= 0) {
            SwingUtilities.invokeLater(() -> {
                int y = index * 48;
                JScrollBar bar = queueScroll.getVerticalScrollBar();
                if (y < bar.getValue() || y + 48 > bar.getValue() + queueScroll.getViewport().getHeight()) {
                    bar.setValue(Math.max(0, y - 40));
                }
            });
        }
    }

    /** 当前视频的大图预览（有 ffmpeg 时显示真实帧）。 */
    private class Preview extends JComponent {
        private VideoItem forItem;
        private Image img;
        private boolean tried;
        private boolean hover;

        Preview() {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("点击播放");
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    app.openVideo(current);
                }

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
            });
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(600, 300);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(300, 140);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            UiKit.aa(g);
            if (forItem != current) {
                forItem = current;
                img = null;
                tried = false;
            }
            int w = getWidth();
            int h = getHeight();
            g.setClip(new RoundRectangle2D.Double(0, 0, w, h, 10, 10));
            if (img == null && !tried && current != null) {
                tried = true;
                img = app.thumb(current, this::repaint);
            }
            if (img != null) {
                UiKit.paintCover(g, img, 0, 0, w, h);
            } else {
                g.setPaint(new java.awt.GradientPaint(0, 0, new Color(0x18212D), w, h, new Color(0x0D131B)));
                g.fillRect(0, 0, w, h);
                g.setColor(Theme.alpha(Theme.ACCENT, hover ? 110 : 70));
                g.setStroke(new java.awt.BasicStroke(1.4f));
                g.draw(new java.awt.geom.Ellipse2D.Double(w / 2.0 - 27, h / 2.0 - 27, 54, 54));
                Icons.draw(g, "play", w / 2.0 + 2, h / 2.0, 22, Theme.alpha(Theme.TEXT, 200));
                g.setFont(Theme.font(11f));
                g.setColor(Theme.alpha(Theme.MUTED, 210));
                FontMetrics fm = g.getFontMetrics();
                String tip = "无缩略图预览 · 点击用系统播放器打开";
                g.drawString(tip, (w - fm.stringWidth(tip)) / 2, (int) (h / 2.0 + 50));
            }
            g.setClip(null);
            g.setColor(Theme.alpha(Theme.LINE, 220));
            g.setStroke(new java.awt.BasicStroke(1f));
            g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 10, 10));
            g.dispose();
        }
    }

    /** 队列中的一行。 */
    private class QueueRow extends JComponent {
        private final int rowIndex;
        private final VideoItem v;
        private final boolean active;
        private boolean hover;

        QueueRow(int rowIndex, VideoItem v, boolean active) {
            this.rowIndex = rowIndex;
            this.v = v;
            this.active = active;
            setPreferredSize(new Dimension(200, 44));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(v.rel);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    setIndex(rowIndex);
                }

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
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            UiKit.aa(g);
            int w = getWidth();
            int h = getHeight() - 2;
            if (active) {
                g.setColor(Theme.alpha(Theme.ACCENT, 42));
                g.fill(new RoundRectangle2D.Double(0, 1, w, h, 8, 8));
                g.setColor(Theme.ACCENT);
                g.fill(new RoundRectangle2D.Double(0, 8, 3, h - 16, 3, 3));
            } else if (hover) {
                g.setColor(Theme.alpha(Theme.SURFACE_3, 170));
                g.fill(new RoundRectangle2D.Double(0, 1, w, h, 8, 8));
            }
            boolean tagged = v.hasAnyTag();
            g.setColor(tagged ? Theme.OK : Theme.alpha(Theme.MUTED, 150));
            g.fill(new RoundRectangle2D.Double(9, h / 2.0 - 3, 6, 6, 6, 6));

            g.setFont(Theme.font(12f));
            g.setColor(active ? Theme.TEXT : Theme.TEXT_2);
            FontMetrics fm = g.getFontMetrics();
            String name = UiKit.ellipsize(fm, v.name(), w - 46);
            g.drawString(name, 22, h / 2 + fm.getAscent() / 2 - 1);

            g.setFont(Theme.font(10f));
            g.setColor(Theme.alpha(Theme.MUTED, 190));
            FontMetrics fm2 = g.getFontMetrics();
            String right = tagged ? "已标注" : "未打标";
            g.drawString(right, w - fm2.stringWidth(right) - 8, h / 2 + fm2.getAscent() / 2 - 1);
            g.dispose();
        }
    }
}
