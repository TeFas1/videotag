package videotag.ui;

import videotag.model.Tag;
import videotag.model.VideoItem;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;

/**
 * 一 / 二 / 三级标签面板：一级、二级单选（再次点击取消），三级多选。
 * <p>
 * 打标大窗口（{@link QuickTagDialog}）与文件夹浏览页底部的打标栏共用同一套交互，
 * 保证两处点击行为、文案完全一致。面板只改模型数据，是否写盘由调用方在
 * {@link #setOnChange(Runnable)} 的回调里决定。
 */
public class TagPalette extends JPanel {

    private final MainFrame app;
    private final int rowH;
    private VideoItem video;
    private Runnable onChange = () -> {
    };

    public TagPalette(MainFrame app) {
        this(app, 44);
    }

    public TagPalette(MainFrame app, int rowHeight) {
        super();
        this.app = app;
        this.rowH = Math.max(34, rowHeight);
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setAlignmentX(Component.LEFT_ALIGNMENT);
        rebuild();
    }

    /** 切换到另一个视频；传 null 表示禁用（标签行置灰但不报错）。 */
    public void setVideo(VideoItem v) {
        this.video = v;
        rebuild();
    }

    public VideoItem video() {
        return video;
    }

    /** 任何一次点击改动后回调（调用方负责 commit / 刷新）。 */
    public void setOnChange(Runnable r) {
        this.onChange = r == null ? () -> {
        } : r;
    }

    /** 标签集合变化（新建标签、外部批量修改）后重建按钮。 */
    public void refresh() {
        rebuild();
    }

    private void rebuild() {
        removeAll();
        add(row(1, "一级", "单选", Theme.L1));
        add(Box.createVerticalStrut(6));
        add(row(2, "二级", "单选", Theme.L2));
        add(Box.createVerticalStrut(6));
        add(row(3, "三级", "多选", Theme.L3));
        revalidate();
        repaint();
    }

    private JComponent row(int level, String title, String mode, Color color) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, rowH));

        JPanel labelBox = new JPanel();
        labelBox.setOpaque(false);
        labelBox.setLayout(new BoxLayout(labelBox, BoxLayout.Y_AXIS));
        labelBox.setPreferredSize(new Dimension(46, rowH));
        labelBox.setMinimumSize(new Dimension(46, rowH));
        JLabel t = UiKit.label(title, 12f, color, true);
        JLabel m = UiKit.label(mode, 10f, Theme.alpha(Theme.MUTED, 200));
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        m.setAlignmentX(Component.LEFT_ALIGNMENT);
        labelBox.add(t);
        labelBox.add(Box.createVerticalStrut(2));
        labelBox.add(m);
        row.add(labelBox, BorderLayout.WEST);

        JPanel strip = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, Math.max(2, (rowH - 26) / 2)));
        strip.setOpaque(false);
        for (Tag tag : app.data().byLevel(level)) {
            boolean sel = level == 3 ? has(tag.id) : tag.id.equals(level == 1
                    ? (video == null ? null : video.l1) : (video == null ? null : video.l2));
            strip.add(UiKit.chip(tag.name, color, sel, () -> toggle(level, tag)));
        }
        UiKit.FlatButton add = UiKit.ghost("+ 新建标签").compact();
        add.setFont(Theme.font(11f));
        add.addActionListener(e -> {
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            app.addTagDialog(owner == null ? app : owner, level, video);
            rebuild();
            onChange.run();
        });
        strip.add(add);

        JScrollPane sp = new JScrollPane(strip);
        sp.setBorder(new EmptyBorder(0, 0, 0, 0));
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        sp.getHorizontalScrollBar().setUnitIncrement(24);
        sp.getHorizontalScrollBar().setOpaque(false);
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 8));
        sp.getHorizontalScrollBar().setUI(new UiKit.ThinScrollBarUI());
        sp.setPreferredSize(new Dimension(0, rowH));
        row.add(sp, BorderLayout.CENTER);
        return row;
    }

    private boolean has(String id) {
        return video != null && video.hasLevel3(id);
    }

    private void toggle(int level, Tag tag) {
        if (video == null) return;
        if (level == 1) {
            video.l1 = tag.id.equals(video.l1) ? null : tag.id;
        } else if (level == 2) {
            video.l2 = tag.id.equals(video.l2) ? null : tag.id;
        } else {
            if (video.l3 == null) video.l3 = new ArrayList<>();
            if (video.l3.contains(tag.id)) video.l3.remove(tag.id);
            else video.l3.add(tag.id);
        }
        rebuild();
        onChange.run();
    }
}
