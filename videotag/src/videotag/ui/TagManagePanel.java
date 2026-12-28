package videotag.ui;

import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.Tag;
import videotag.model.VideoItem;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 独立的「标签管理」页面（嵌在主窗口里，不依赖弹窗）：
 * 三列分别管理一级 / 二级 / 三级标签，新增、改名、删除全部行内完成。
 */
public class TagManagePanel extends JPanel {

    private static final String NORMAL = "normal";
    private static final String EDIT = "edit";
    private static final String DELETE = "delete";

    private final MainFrame app;
    private final JPanel columns = new JPanel(new GridLayout(1, 3, 14, 0));
    private final Map<String, String> state = new HashMap<>();
    private final Map<String, String> errors = new HashMap<>();

    public TagManagePanel(MainFrame app) {
        super(new BorderLayout(0, 12));
        this.app = app;
        setOpaque(false);
        setBorder(new EmptyBorder(2, 18, 14, 12));
        columns.setOpaque(false);
        add(header(), BorderLayout.NORTH);
        add(columns, BorderLayout.CENTER);
        refresh();
    }

    private JComponent header() {
        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);

        JPanel text = UiKit.column();
        JLabel title = UiKit.label("标签管理", 16f, Theme.TEXT, true);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel sub = UiKit.label("一级 / 二级标签每个视频只能有一个，三级标签可多选；所有标签都由你手动创建。",
                11.5f, Theme.MUTED);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(title);
        text.add(Box.createVerticalStrut(4));
        text.add(sub);
        head.add(text, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        UiKit.FlatButton back = UiKit.ghost("← 返回视频列表").compact();
        back.addActionListener(e -> app.closeTagManagerPage());
        right.add(back);
        head.add(right, BorderLayout.EAST);
        return head;
    }

    /** 重新渲染整页（标签增删改后调用）。 */
    public void refresh() {
        columns.removeAll();
        for (int level = 1; level <= 3; level++) {
            columns.add(column(level));
        }
        columns.revalidate();
        columns.repaint();
        revalidate();
        repaint();
    }

    private JComponent column(final int level) {
        UiKit.RoundedPanel card = new UiKit.RoundedPanel(10, Theme.alpha(Theme.SURFACE, 238), Theme.LINE);
        card.setLayout(new BorderLayout(0, 10));
        card.setBorder(new EmptyBorder(12, 12, 12, 12));

        String title = level == 1 ? "一级标签" : level == 2 ? "二级标签" : "三级标签";
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(UiKit.label(title + (level == 3 ? "（多选）" : "（单选）"), 13f, Theme.levelColor(level), true),
                BorderLayout.WEST);
        head.add(UiKit.label(app.data().byLevel(level).size() + " 个", 11f, Theme.MUTED), BorderLayout.EAST);

        // ---- 新增区
        UiKit.DarkField nameField = new UiKit.DarkField("新标签名称，回车添加");
        nameField.setPreferredSize(new Dimension(140, 32));
        nameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        UiKit.DarkField groupField = null;
        JPanel fields = UiKit.column();
        fields.add(nameField);
        if (level == 2) {
            groupField = new UiKit.DarkField("分组：作者 / 剧名（可空）");
            groupField.setPreferredSize(new Dimension(140, 32));
            groupField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            fields.add(Box.createVerticalStrut(6));
            fields.add(groupField);
        }

        final UiKit.DarkField gf = groupField;
        JPanel btnRow = new JPanel(new BorderLayout());
        btnRow.setOpaque(false);
        UiKit.FlatButton addBtn = UiKit.subtle("＋ 添加标签").compact();
        addBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        btnRow.add(addBtn, BorderLayout.CENTER);

        JLabel addError = UiKit.label("", 10f, Theme.DANGER);
        addError.setAlignmentX(Component.LEFT_ALIGNMENT);

        Runnable doAdd = () -> addTag(level, nameField, gf, addError);
        addBtn.addActionListener(e -> doAdd.run());
        nameField.addActionListener(e -> doAdd.run());
        if (gf != null) gf.addActionListener(e -> doAdd.run());

        UiKit.ScrollColumn addBox = UiKit.scrollColumn();
        addBox.add(fields);
        addBox.add(Box.createVerticalStrut(6));
        addBox.add(btnRow);
        addBox.add(Box.createVerticalStrut(2));
        addBox.add(addError);
        String addKey = "add" + level;
        addError.setText(errors.getOrDefault(addKey, " "));

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(addBox, BorderLayout.CENTER);

        // ---- 列表
        UiKit.ScrollColumn list = UiKit.scrollColumn();
        List<Tag> tags = app.data().byLevel(level);
        if (tags.isEmpty()) {
            JLabel empty = UiKit.label("暂无标签，在上方输入名称添加", 11f, Theme.alpha(Theme.MUTED, 200));
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            list.add(empty);
        }
        for (Tag t : tags) list.add(row(t));
        JScrollPane sp = UiKit.scroll(list);

        JPanel center = new JPanel(new BorderLayout(0, 6));
        center.setOpaque(false);
        center.add(top, BorderLayout.NORTH);
        center.add(sp, BorderLayout.CENTER);

        card.add(center, BorderLayout.CENTER);
        return card;
    }

    private void addTag(int level, JTextField nameField, JTextField groupField, JLabel error) {
        String name = nameField.getText() == null ? "" : nameField.getText().trim();
        String key = "add" + level;
        if (name.isEmpty()) {
            errors.put(key, "请输入标签名称");
            error.setText(errors.get(key));
            nameField.requestFocusInWindow();
            return;
        }
        for (Tag t : app.data().byLevel(level)) {
            if (t.name.equalsIgnoreCase(name)) {
                errors.put(key, "已有同名标签：" + name);
                error.setText(errors.get(key));
                nameField.requestFocusInWindow();
                return;
            }
        }
        errors.remove(key);
        Tag tag = new Tag(AppData.newId(), name, level);
        if (level == 2 && groupField != null) tag.group = groupField.getText().trim();
        app.data().addTag(tag);
        app.commit();
        app.refreshAll();
        refresh();
    }

    private JComponent row(Tag t) {
        String st = state.getOrDefault(t.id, NORMAL);
        if (EDIT.equals(st)) return editRow(t);
        if (DELETE.equals(st)) return deleteRow(t);
        return normalRow(t);
    }

    private JComponent normalRow(final Tag t) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(5, 6, 5, 4));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
        row.setPreferredSize(new Dimension(180, 52));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel text = UiKit.column();
        UiKit.EllipsisLabel nameLabel = UiKit.ellipsis(t.name, 12.5f, Theme.TEXT, false);
        nameLabel.setToolTipText(t.name);
        JLabel meta = UiKit.label(metaLine(t), 10f, Theme.MUTED);
        text.add(nameLabel);
        text.add(Box.createVerticalStrut(1));
        text.add(meta);
        row.add(text, BorderLayout.CENTER);

        JPanel ops = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        ops.setOpaque(false);
        UiKit.FlatButton edit = UiKit.ghost("改").compact();
        edit.setFont(Theme.font(11f));
        edit.setToolTipText("重命名 / 修改分组");
        edit.addActionListener(e -> {
            state.put(t.id, EDIT);
            errors.remove(t.id);
            refresh();
        });
        UiKit.FlatButton del = UiKit.ghost("删").compact();
        del.setFont(Theme.font(11f));
        del.setToolTipText("删除这个标签");
        del.addActionListener(e -> {
            state.put(t.id, DELETE);
            refresh();
        });
        ops.add(edit);
        ops.add(del);
        row.add(ops, BorderLayout.EAST);
        return row;
    }

    private JComponent editRow(final Tag t) {
        JPanel row = UiKit.column();
        row.setBorder(new EmptyBorder(5, 6, 6, 4));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 118));

        UiKit.DarkField nameField = new UiKit.DarkField("标签名称");
        nameField.setText(t.name);
        nameField.setPreferredSize(new Dimension(140, 30));
        nameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        row.add(nameField);

        final UiKit.DarkField groupField;
        if (t.level == 2) {
            row.add(Box.createVerticalStrut(4));
            groupField = new UiKit.DarkField("分组：作者 / 剧名（可空）");
            groupField.setText(t.group == null ? "" : t.group);
            groupField.setPreferredSize(new Dimension(140, 30));
            groupField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            row.add(groupField);
        } else {
            groupField = null;
        }

        JLabel error = UiKit.label(errors.getOrDefault(t.id, " "), 10f, Theme.DANGER);
        error.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.add(Box.createVerticalStrut(2));
        row.add(error);

        JPanel ops = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        ops.setOpaque(false);
        ops.setAlignmentX(Component.LEFT_ALIGNMENT);
        UiKit.FlatButton save = UiKit.primary("保存").compact();
        save.addActionListener(e -> {
            String name = nameField.getText() == null ? "" : nameField.getText().trim();
            if (name.isEmpty()) {
                errors.put(t.id, "名称不能为空");
                error.setText(errors.get(t.id));
                return;
            }
            for (Tag o : app.data().byLevel(t.level)) {
                if (!o.id.equals(t.id) && o.name.equalsIgnoreCase(name)) {
                    errors.put(t.id, "已有同名标签");
                    error.setText(errors.get(t.id));
                    return;
                }
            }
            errors.remove(t.id);
            t.name = name;
            if (t.level == 2 && groupField != null) t.group = groupField.getText().trim();
            state.remove(t.id);
            app.commit();
            app.refreshAll();
            refresh();
        });
        UiKit.FlatButton cancel = UiKit.ghost("取消").compact();
        cancel.addActionListener(e -> {
            state.remove(t.id);
            errors.remove(t.id);
            refresh();
        });
        ops.add(save);
        ops.add(cancel);
        row.add(ops);
        return row;
    }

    private JComponent deleteRow(final Tag t) {
        JPanel row = UiKit.column();
        row.setBorder(new EmptyBorder(5, 6, 6, 4));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        JLabel ask = UiKit.html("删除「" + t.name + "」？将从 " + countUsage(t.id) + " 个视频中移除",
                11f, Theme.WARN, false, 180);
        ask.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.add(ask);
        row.add(Box.createVerticalStrut(6));

        JPanel ops = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        ops.setOpaque(false);
        ops.setAlignmentX(Component.LEFT_ALIGNMENT);
        UiKit.FlatButton yes = UiKit.danger("确认删除").compact();
        yes.addActionListener(e -> {
            app.deleteTag(t);
            state.remove(t.id);
            app.commit();
            app.refreshAll();
            refresh();
        });
        UiKit.FlatButton no = UiKit.ghost("取消").compact();
        no.addActionListener(e -> {
            state.remove(t.id);
            refresh();
        });
        ops.add(yes);
        ops.add(no);
        row.add(ops);
        return row;
    }

    private String metaLine(Tag t) {
        StringBuilder sb = new StringBuilder();
        if (t.level == 2 && t.group != null && !t.group.isEmpty()) sb.append(t.group).append(" · ");
        sb.append("用于 ").append(countUsage(t.id)).append(" 个视频");
        return sb.toString();
    }

    private int countUsage(String tagId) {
        int n = 0;
        for (VideoItem v : app.data().videos) if (app.hasTag(v, tagId)) n++;
        return n;
    }
}
