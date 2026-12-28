package videotag.ui;

import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/** 右侧详情面板：查看/编辑单个视频的标签、备注与文件操作。 */
public class Inspector extends JPanel {

    private final MainFrame app;
    private final JPanel card;
    private VideoItem video;
    private final Map<Integer, UiKit.WrapPanel> chipPanels = new LinkedHashMap<>();
    private final SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm");

    public Inspector(MainFrame app) {
        super(new BorderLayout());
        this.app = app;
        setOpaque(false);
        setPreferredSize(new Dimension(326, 0));
        setBorder(new EmptyBorder(0, 0, 0, 18));

        card = new UiKit.RoundedPanel(12, Theme.alpha(Theme.SURFACE, 236), Theme.LINE);
        card.setLayout(new BorderLayout());
        card.setBorder(new EmptyBorder(14, 14, 12, 12));
        add(card, BorderLayout.CENTER);
        setVideo(null);
    }

    public void setVideo(VideoItem v) {
        this.video = v;
        rebuild();
    }

    public VideoItem video() {
        return video;
    }

    public void rebuild() {
        card.removeAll();
        chipPanels.clear();
        if (video == null) {
            card.add(placeholder(), BorderLayout.CENTER);
            card.revalidate();
            card.repaint();
            return;
        }
        UiKit.ScrollColumn content = UiKit.scrollColumn();
        content.setBorder(new EmptyBorder(0, 0, 0, 2));

        content.add(preview());
        content.add(Box.createVerticalStrut(10));

        JPanel titleRow = new JPanel(new BorderLayout(6, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(LEFT_ALIGNMENT);
        JLabel name = UiKit.html(video.name(), 14f, Theme.TEXT, true, 252);
        titleRow.add(name, BorderLayout.CENTER);
        JLabel fav = UiKit.label(video.favorite ? "★" : "☆", 18f, video.favorite ? Theme.WARN : Theme.MUTED, true);
        fav.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        fav.setToolTipText(video.favorite ? "取消收藏" : "加入收藏");
        fav.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                app.toggleFavorite(video);
                rebuild();
            }
        });
        titleRow.add(fav, BorderLayout.EAST);
        content.add(titleRow);
        content.add(Box.createVerticalStrut(6));

        Library lib = app.data().library(video.libId);
        String where = (lib == null ? "未知媒体库" : lib.name) + " / " + video.dir();
        JLabel path = UiKit.html(where, 11f, Theme.MUTED, false, 252);
        path.setAlignmentX(LEFT_ALIGNMENT);
        content.add(path);
        content.add(Box.createVerticalStrut(6));

        boolean online = app.libs().online(video);
        File f = app.libs().file(video);
        String meta = (online ? humanSize(video.size) : "文件不在线")
                + " · 修改于 " + fmt.format(new Date(Math.max(0, video.mtime)));
        JLabel metaLabel = UiKit.label(meta, 11f, online ? Theme.MUTED : Theme.WARN);
        metaLabel.setAlignmentX(LEFT_ALIGNMENT);
        content.add(metaLabel);
        content.add(Box.createVerticalStrut(12));

        JComponent sep = sep();
        content.add(sep);

        content.add(tagSection(1, "一级标签 · 单选", video.l1));
        content.add(Box.createVerticalStrut(8));
        content.add(tagSection(2, "二级标签 · 单选", video.l2));
        content.add(Box.createVerticalStrut(8));
        content.add(tagSection(3, "三级标签 · 多选", null));

        content.add(Box.createVerticalStrut(10));
        JLabel noteLabel = UiKit.label("备注", 12f, Theme.MUTED);
        noteLabel.setAlignmentX(LEFT_ALIGNMENT);
        content.add(noteLabel);
        content.add(Box.createVerticalStrut(6));
        UiKit.DarkArea note = new UiKit.DarkArea();
        note.setText(video.note == null ? "" : video.note);
        note.setRows(3);
        note.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                if (!note.getText().equals(video.note)) {
                    video.note = note.getText();
                    app.commit();
                }
            }
        });
        JPanel noteWrap = UiKit.fillPanel(new BorderLayout());
        noteWrap.add(note, BorderLayout.CENTER);
        JScrollPane noteScroll = UiKit.scroll(noteWrap);
        noteScroll.setPreferredSize(new Dimension(260, 76));
        noteScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        noteScroll.setAlignmentX(LEFT_ALIGNMENT);
        content.add(noteScroll);

        content.add(Box.createVerticalStrut(14));
        content.add(actions(online));
        content.add(Box.createVerticalStrut(8));

        JScrollPane sp = UiKit.scroll(content);
        card.add(sp, BorderLayout.CENTER);
        card.revalidate();
        card.repaint();
    }

    private JComponent placeholder() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel l = UiKit.html("未选择视频\n\n在左侧列表中选择一个视频，即可查看详情并快速打标。", 12f, Theme.MUTED, false, 240);
        l.setVerticalAlignment(javax.swing.SwingConstants.CENTER);
        l.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        l.setBorder(new EmptyBorder(0, 6, 0, 6));
        p.add(l, BorderLayout.CENTER);
        return p;
    }

    private JComponent sep() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(1, 1));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        p.setBorder(javax.swing.BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE));
        return p;
    }

    private JComponent preview() {
        ThumbBox box = new ThumbBox();
        box.setAlignmentX(LEFT_ALIGNMENT);
        box.setPreferredSize(new Dimension(280, 142));
        box.setMaximumSize(new Dimension(Integer.MAX_VALUE, 142));
        box.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                app.openVideo(video);
            }
        });
        box.setToolTipText("点击播放");
        return box;
    }

    private JComponent tagSection(int level, String title, String selectedId) {
        JPanel box = UiKit.column();
        box.setAlignmentX(LEFT_ALIGNMENT);

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setAlignmentX(LEFT_ALIGNMENT);
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        head.add(UiKit.label(title, 12f, Theme.MUTED), BorderLayout.WEST);
        UiKit.FlatButton add = UiKit.ghost("+ 新建").compact();
        add.setFont(Theme.font(11f));
        add.setPreferredSize(new Dimension(66, 24));
        add.addActionListener(e -> app.addTagDialog(level, video));
        head.add(add, BorderLayout.EAST);
        box.add(head);
        box.add(Box.createVerticalStrut(6));

        UiKit.WrapPanel wp = new UiKit.WrapPanel(6, 6);
        wp.setAlignmentX(LEFT_ALIGNMENT);
        wp.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        fillChips(wp, level, selectedId);
        chipPanels.put(level, wp);
        box.add(wp);
        return box;
    }

    private void fillChips(UiKit.WrapPanel wp, int level, String selectedId) {
        wp.removeAll();
        java.util.List<Tag> tags = app.data().byLevel(level);
        if (tags.isEmpty()) {
            JLabel empty = UiKit.label("还没有该等级标签，点右侧「+ 新建」", 11f, Theme.alpha(Theme.MUTED, 200));
            wp.add(empty);
            return;
        }
        for (Tag t : tags) {
            boolean sel = level == 3
                    ? video.hasLevel3(t.id)
                    : (t.id.equals(level == 1 ? video.l1 : video.l2));
            UiKit.Chip chip = UiKit.chip(t.name, Theme.levelColor(level), sel, () -> toggle(level, t));
            wp.add(chip);
        }
    }

    private void toggle(int level, Tag t) {
        if (level == 1) {
            video.l1 = t.id.equals(video.l1) ? null : t.id;
        } else if (level == 2) {
            video.l2 = t.id.equals(video.l2) ? null : t.id;
        } else {
            if (video.l3 == null) video.l3 = new java.util.ArrayList<>();
            if (video.l3.contains(t.id)) video.l3.remove(t.id);
            else video.l3.add(t.id);
        }
        app.afterTagChange(video);
        refreshChips();
    }

    /** 仅刷新标签区域，避免整页重建导致的滚动跳动。 */
    public void refreshChips() {
        if (video == null) return;
        if (chipPanels.isEmpty()) {
            rebuild();
            return;
        }
        UiKit.WrapPanel p1 = chipPanels.get(1);
        UiKit.WrapPanel p2 = chipPanels.get(2);
        UiKit.WrapPanel p3 = chipPanels.get(3);
        if (p1 != null) fillChips(p1, 1, video.l1);
        if (p2 != null) fillChips(p2, 2, video.l2);
        if (p3 != null) fillChips(p3, 3, null);
        for (UiKit.WrapPanel p : chipPanels.values()) {
            p.revalidate();
            p.repaint();
        }
    }

    private JComponent actions(boolean online) {
        UiKit.WrapPanel wp = new UiKit.WrapPanel(6, 6);
        wp.setAlignmentX(LEFT_ALIGNMENT);
        wp.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        UiKit.FlatButton play = UiKit.primary("播放").icon("play").compact();
        play.addActionListener(e -> app.openVideo(video));
        UiKit.FlatButton rename = UiKit.ghost("重命名").icon("edit").compact();
        rename.addActionListener(e -> app.renameVideo(video));
        UiKit.FlatButton move = UiKit.ghost("移动").icon("move").compact();
        move.addActionListener(e -> app.moveVideo(video));
        UiKit.FlatButton folder = UiKit.ghost("文件夹").icon("folder").compact();
        folder.addActionListener(e -> app.showInExplorer(video));
        UiKit.FlatButton auto = UiKit.subtle("智能匹配").icon("star").compact();
        auto.setToolTipText("根据文件名/文件夹名自动匹配已有标签");
        auto.addActionListener(e -> {
            app.autoMatchTags(video);
            rebuild();
        });
        UiKit.FlatButton clear = UiKit.danger("清除标签").compact();
        clear.addActionListener(e -> {
            if (UiKit.confirm(this.app, "清除标签", "将清除该视频的全部标签（不会影响视频文件）。是否继续？", "清除")) {
                video.clearTags();
                app.afterTagChange(video);
                rebuild();
            }
        });
        wp.add(play);
        wp.add(rename);
        wp.add(move);
        wp.add(folder);
        wp.add(auto);
        wp.add(clear);

        JPanel box = UiKit.column();
        box.setAlignmentX(LEFT_ALIGNMENT);
        box.add(wp);
        if (!online) {
            box.add(Box.createVerticalStrut(6));
            JLabel warn = UiKit.label("硬盘未连接：文件操作已禁用，标签仍可编辑", 11f, Theme.WARN);
            warn.setAlignmentX(LEFT_ALIGNMENT);
            box.add(warn);
        }
        return box;
    }

    public static String humanSize(long bytes) {
        if (bytes <= 0) return "0 B";
        String[] u = {"B", "KB", "MB", "GB", "TB"};
        int i = 0;
        double d = bytes;
        while (d >= 1024 && i < u.length - 1) {
            d /= 1024;
            i++;
        }
        return String.format("%.1f %s", d, u[i]);
    }

    private static final int LEFT_ALIGNMENT = 0;

    /** 缩略图预览块。 */
    private class ThumbBox extends JComponent {
        private Image img;
        private boolean tried;

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            UiKit.aa(g);
            int w = getWidth();
            int h = getHeight();
            g.setClip(new RoundRectangle2D.Double(0, 0, w, h, 10, 10));
            if (img == null && !tried) {
                tried = true;
                img = app.thumb(video, this::repaint);
            }
            if (img != null) {
                UiKit.paintCover(g, img, 0, 0, w, h);
            } else {
                g.setPaint(new GradientPaint(0, 0, new Color(0x1A2431), w, h, new Color(0x0F151D)));
                g.fillRect(0, 0, w, h);
                g.setColor(Theme.alpha(Theme.ACCENT, 60));
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 10, 10));
                g.setColor(Theme.alpha(Theme.TEXT_2, 210));
                FontMetrics fm = g.getFontMetrics(Theme.font(12f));
                g.setFont(Theme.font(12f));
                String t = "点击播放";
                g.drawString(t, (w - fm.stringWidth(t)) / 2, h / 2 + fm.getAscent() / 2);
                Icons.draw(g, "play", w / 2.0, h / 2.0 - 22, 18, Theme.alpha(Theme.TEXT_2, 200));
            }
            g.setColor(Theme.alpha(Theme.LINE, 200));
            g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 10, 10));
            g.dispose();
        }
    }
}
