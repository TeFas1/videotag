package videotag.ui;

import videotag.model.Tag;
import videotag.model.VideoItem;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 「给此文件夹打标」对话框：一次给文件夹（可含子文件夹）里的全部视频套用标签。 */
public final class FolderTagDialog {

    private FolderTagDialog() {
    }

    public static void open(MainFrame app, Window owner, String dir, boolean includeSubDefault) {
        List<VideoItem> all = app.folderTagTargets(dir, true);
        if (all.isEmpty()) {
            UiKit.info(owner, "这个文件夹没有视频", "该文件夹（含子文件夹）下没有视频记录。");
            return;
        }
        String name = dir.isEmpty() ? "媒体库根目录" : dir.substring(dir.lastIndexOf('/') + 1);
        UiKit.DarkDialog d = new UiKit.DarkDialog(owner, "给文件夹打标 · " + name);
        JPanel body = d.body();
        body.setLayout(new BorderLayout(0, 10));

        String[] l1 = {null};
        String[] l2 = {null};
        Set<String> l3 = new LinkedHashSet<>();
        boolean[] includeSub = {includeSubDefault};
        boolean[] remember = {false};

        JLabel head = UiKit.label("文件夹：" + (dir.isEmpty() ? "（库根目录）" : dir), 11f, Theme.MUTED);
        head.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 0, 2));
        body.add(head, BorderLayout.NORTH);

        UiKit.ScrollColumn col = UiKit.scrollColumn();
        col.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 2));
        JPanel palette = new JPanel(new BorderLayout());
        palette.setOpaque(false);
        col.add(palette);

        JPanel scope = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        scope.setOpaque(false);
        scope.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 0, 0, 0));
        UiKit.Chip[] scopeChips = new UiKit.Chip[2];
        Runnable[] syncScope = new Runnable[1];
        scopeChips[0] = UiKit.chip("仅当前文件夹", Theme.ACCENT, !includeSub[0], () -> {
            includeSub[0] = false;
            syncScope[0].run();
        });
        scopeChips[1] = UiKit.chip("含子文件夹", Theme.ACCENT, includeSub[0], () -> {
            includeSub[0] = true;
            syncScope[0].run();
        });
        syncScope[0] = () -> {
            scopeChips[0].setSelectedState(!includeSub[0]);
            scopeChips[1].setSelectedState(includeSub[0]);
            scopeChips[0].setToolTipText(app.folderTagTargets(dir, false).size() + " 个视频");
            scopeChips[1].setToolTipText(app.folderTagTargets(dir, true).size() + " 个视频");
        };
        scope.add(scopeChips[0]);
        scope.add(scopeChips[1]);
        col.add(scope);

        final Runnable[] rebuild = new Runnable[1];
        JPanel rememberRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        rememberRow.setOpaque(false);
        UiKit.Chip rem = UiKit.chip("记住这个文件夹的标签（以后移入的视频自动套用）", Theme.OK, false, () -> {
            remember[0] = !remember[0];
            rebuild[0].run();
        });
        rememberRow.add(rem);
        col.add(rememberRow);
        JLabel remHint = UiKit.label("规则按“媒体库 + 文件夹路径”记录：文件夹改名或删除后失效，已打好的标签不受影响。",
                10f, Theme.alpha(Theme.MUTED, 210));
        remHint.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 4, 6, 4));
        col.add(remHint);

        JLabel count = UiKit.label("", 11f, Theme.MUTED);
        count.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 0, 4));
        col.add(count);

        rebuild[0] = () -> {
            palette.removeAll();
            palette.add(tagRows(app, owner, l1, l2, l3, rebuild), BorderLayout.CENTER);
            rem.setSelectedState(remember[0]);
            int n = app.folderTagTargets(dir, includeSub[0]).size();
            count.setText("将影响 " + n + " 个视频" + (includeSub[0] ? "（含子文件夹）" : "")
                    + "；一级/二级未选择时保持原样，三级只增不减。");
            palette.revalidate();
            palette.repaint();
        };
        rebuild[0].run();
        syncScope[0].run();

        javax.swing.JScrollPane sp = UiKit.scroll(col);
        sp.setPreferredSize(new java.awt.Dimension(620, 360));
        body.add(sp, BorderLayout.CENTER);

        UiKit.FlatButton cancel = UiKit.ghost("取消");
        cancel.addActionListener(e -> d.dispose());
        UiKit.FlatButton apply = UiKit.primary("开始打标").icon("check");
        apply.addActionListener(e -> {
            if (l1[0] == null && l2[0] == null && l3.isEmpty()) {
                UiKit.info(d, "还没有选择标签", "请至少选择一个一级 / 二级 / 三级标签。");
                return;
            }
            List<VideoItem> list = app.folderTagTargets(dir, includeSub[0]);
            if (list.isEmpty()) {
                UiKit.info(d, "没有可打标的视频", "该范围内没有视频记录。");
                return;
            }
            int over = 0;
            for (VideoItem v : list) {
                if (l1[0] != null && v.l1 != null && !v.l1.equals(l1[0])) over++;
                if (l2[0] != null && v.l2 != null && !v.l2.equals(l2[0])) over++;
            }
            StringBuilder desc = new StringBuilder();
            if (l1[0] != null) desc.append("一级=").append(app.data().tagName(l1[0])).append("  ");
            if (l2[0] != null) desc.append("二级=").append(app.data().tagName(l2[0])).append("  ");
            if (!l3.isEmpty()) {
                desc.append("新增三级=");
                for (String id : l3) desc.append(app.data().tagName(id)).append(' ');
            }
            String msg = "将给 " + list.size() + " 个视频打标" + (includeSub[0] ? "（含子文件夹）" : "") + "：\n\n"
                    + desc + "\n" + (l3.isEmpty() ? "" : "（原有其他三级标签不会被删除）\n")
                    + (over > 0 ? "\n注意：" + over + " 个视频原有的一级/二级标签会被覆盖。\n" : "")
                    + (remember[0] ? "\n并记住这个文件夹的标签，以后移入的视频自动套用。\n" : "")
                    + "\n是否继续？";
            if (!UiKit.confirm(d, "确认批量打标", msg, "开始打标")) return;

            int n = app.applyFolderTagsNow(list, l1[0], l2[0], new ArrayList<>(l3));
            boolean saved = remember[0] && app.rememberFolderRule(dir, includeSub[0], l1[0], l2[0], new ArrayList<>(l3));
            app.commit();
            app.refreshAfterBulk();
            d.dispose();
            UiKit.info(owner, "已完成", "已为 " + n + " 个视频更新标签。"
                    + (saved ? "\n\n已记住该文件夹的标签规则。" : ""));
        });
        d.buttons(cancel, apply);
        d.showDialog();
    }

    private static JComponent tagRows(MainFrame app, Window owner, String[] l1, String[] l2,
                                      Set<String> l3, Runnable[] rebuild) {
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.add(row(app, owner, 1, "一级", Theme.L1, true, l1, l3, rebuild));
        col.add(Box.createVerticalStrut(8));
        col.add(row(app, owner, 2, "二级", Theme.L2, true, l2, l3, rebuild));
        col.add(Box.createVerticalStrut(8));
        col.add(row(app, owner, 3, "三级", Theme.L3, false, null, l3, rebuild));
        return col;
    }

    private static JComponent row(MainFrame app, Window owner, int level, String title, Color color,
                                  boolean single, String[] singleValue,
                                  Set<String> multi, Runnable[] rebuild) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 46));

        JLabel label = UiKit.label(title, 12f, color, true);
        label.setPreferredSize(new java.awt.Dimension(46, 24));
        row.add(label, BorderLayout.WEST);

        JPanel strip = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        strip.setOpaque(false);
        if (single) {
            strip.add(UiKit.chip("不修改", Theme.MUTED, singleValue[0] == null, () -> {
                singleValue[0] = null;
                rebuild[0].run();
            }));
        }
        for (Tag t : app.data().byLevel(level)) {
            boolean sel = single ? t.id.equals(singleValue[0]) : multi.contains(t.id);
            strip.add(UiKit.chip(t.name, color, sel, () -> {
                if (single) {
                    singleValue[0] = t.id.equals(singleValue[0]) ? null : t.id;
                } else {
                    if (multi.contains(t.id)) multi.remove(t.id);
                    else multi.add(t.id);
                }
                rebuild[0].run();
            }));
        }
        UiKit.FlatButton add = UiKit.ghost("+ 新建").compact();
        add.setFont(Theme.font(11f));
        add.addActionListener(e -> {
            app.addTagDialog(owner, level, null);
            rebuild[0].run();
        });
        strip.add(add);

        javax.swing.JScrollPane sp = new javax.swing.JScrollPane(strip);
        sp.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
        sp.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        sp.getHorizontalScrollBar().setUnitIncrement(24);
        sp.getHorizontalScrollBar().setOpaque(false);
        sp.getHorizontalScrollBar().setPreferredSize(new java.awt.Dimension(0, 8));
        sp.getHorizontalScrollBar().setUI(new UiKit.ThinScrollBarUI());
        sp.setPreferredSize(new java.awt.Dimension(0, 46));
        row.add(sp, BorderLayout.CENTER);
        return row;
    }
}
