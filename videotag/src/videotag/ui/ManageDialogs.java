package videotag.ui;

import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;
import videotag.store.Scanner;
import videotag.store.Store;
import videotag.store.Thumbs;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 各种管理/设置弹窗。 */
public final class ManageDialogs {

    private ManageDialogs() {
    }


    // ------------------------------------------------------------ 大类

    public static void showCollectionManager(Window owner, MainFrame app) {
        UiKit.DarkDialog d = new UiKit.DarkDialog(owner, "大类管理", 640, 460);
        JPanel host = new JPanel(new BorderLayout(0, 10));
        host.setOpaque(false);
        d.body().add(host, BorderLayout.CENTER);

        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            host.removeAll();
            UiKit.ScrollColumn list = UiKit.scrollColumn();
            List<CollectionDef> cols = app.data().collections;
            if (cols.isEmpty()) list.add(UiKit.label("还没有大类，点击下方按钮创建。", 12f, Theme.MUTED));
            for (CollectionDef c : cols) {
                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setOpaque(false);
                row.setBorder(new EmptyBorder(6, 4, 6, 4));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
                String desc = c.tagIds.isEmpty() ? "全部视频" : String.join(" + ", names(app, c));
                desc += " · 分组：" + groupLabel(c.groupBy) + " · 匹配：" + (c.matchAny ? "任一" : "全部");
                JPanel text = new JPanel();
                text.setOpaque(false);
                text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
                JLabel n = UiKit.label(c.name, 12.5f, Theme.TEXT, true);
                JLabel s = UiKit.label(desc, 11f, Theme.MUTED);
                text.add(n);
                text.add(s);
                row.add(text, BorderLayout.CENTER);

                JPanel ops = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
                ops.setOpaque(false);
                UiKit.FlatButton edit = UiKit.ghost("编辑").compact();
                edit.setFont(Theme.font(11f));
                edit.addActionListener(e -> {
                    showCollectionEditor(d, app, c);
                    refresh[0].run();
                });
                ops.add(edit);
                UiKit.FlatButton del = UiKit.ghost("删").compact();
                del.setFont(Theme.font(11f));
                del.addActionListener(e -> {
                    if (UiKit.confirm(d, "删除大类", "只会删除这个浏览入口，不会删除视频或标签。\n\n删除「"
                            + c.name + "」？", "删除")) {
                        app.deleteCollectionFlow(c);
                        refresh[0].run();
                    }
                });
                ops.add(del);
                row.add(ops, BorderLayout.EAST);
                list.add(row);
            }
            JScrollPane sp = UiKit.scroll(list);
            host.add(sp, BorderLayout.CENTER);

            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            UiKit.FlatButton add = UiKit.primary("+ 新建大类").compact();
            add.addActionListener(e -> {
                showCollectionEditor(d, app, null);
                refresh[0].run();
            });
            bottom.add(add, BorderLayout.WEST);
            host.add(bottom, BorderLayout.SOUTH);
            host.revalidate();
            host.repaint();
        };
        refresh[0].run();

        UiKit.FlatButton close = UiKit.ghost("关闭");
        close.addActionListener(e -> d.dispose());
        d.buttons(close);
        d.showDialog();
    }

    private static List<String> names(MainFrame app, CollectionDef c) {
        List<String> out = new ArrayList<>();
        for (String id : c.tagIds) {
            Tag t = app.data().tag(id);
            if (t != null) out.add(t.name);
        }
        return out;
    }

    private static String groupLabel(String groupBy) {
        if ("L1".equals(groupBy)) return "一级标签";
        if ("L2".equals(groupBy)) return "二级标签";
        if ("L3".equals(groupBy)) return "三级标签";
        return "不分组";
    }

    public static void showCollectionEditor(Window owner, MainFrame app, CollectionDef existing) {
        boolean isNew = existing == null;
        CollectionDef col = isNew ? new CollectionDef(AppData.newId(), "") : existing;
        UiKit.DarkDialog d = new UiKit.DarkDialog(owner, isNew ? "新建浏览大类" : "编辑浏览大类", 720, 560);

        UiKit.Form form = new UiKit.Form();
        UiKit.DarkField nameField = new UiKit.DarkField("例如：舞蹈、舞蹈+现代舞、作者合集");
        nameField.setText(col.name);
        form.add("大类名称", nameField);
        form.hint("点击下方标签组合成大类的筛选条件；不选任何标签则显示全部视频。");

        final List<String> picked = new ArrayList<>(col.tagIds);
        for (int level = 1; level <= 3; level++) {
            List<Tag> tags = app.data().byLevel(level);
            if (tags.isEmpty()) continue;
            UiKit.WrapPanel wp = new UiKit.WrapPanel(6, 6);
            String label = level == 1 ? "一级标签" : level == 2 ? "二级标签" : "三级标签";
            for (Tag t : tags) {
                UiKit.Chip chip = UiKit.chip(t.name, Theme.levelColor(level), picked.contains(t.id), () -> {
                });
                chip.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        if (picked.contains(t.id)) {
                            picked.remove(t.id);
                            chip.setSelectedState(false);
                        } else {
                            picked.add(t.id);
                            chip.setSelectedState(true);
                        }
                    }
                });
                wp.add(chip);
            }
            JPanel holder = new JPanel(new BorderLayout());
            holder.setOpaque(false);
            holder.add(wp, BorderLayout.NORTH);
            form.add(label, holder);
        }

        final String[] matchMode = {col.matchAny ? "ANY" : "ALL"};
        final String[] groupBy = {col.groupBy == null ? "NONE" : col.groupBy};
        form.add("匹配方式", choiceRow(new String[]{"ALL", "ANY"}, new String[]{"同时满足所有标签", "满足任意一个标签"}, matchMode));
        form.add("结果分组", choiceRow(new String[]{"NONE", "L1", "L2", "L3"},
                new String[]{"不分组", "按一级标签", "按二级标签", "按三级标签"}, groupBy));

        JScrollPane sp = UiKit.scroll(form);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(sp, BorderLayout.CENTER);
        d.body().add(wrap, BorderLayout.CENTER);

        UiKit.FlatButton cancel = UiKit.ghost("取消");
        cancel.addActionListener(e -> d.dispose());
        UiKit.FlatButton save = UiKit.primary(isNew ? "创建" : "保存");
        save.addActionListener(e -> {
            String name = nameField.getText().trim();
            if (name.isEmpty()) {
                UiKit.info(d, "请填写名称", "大类名称不能为空。");
                return;
            }
            col.name = name;
            col.tagIds = new ArrayList<>(picked);
            col.matchAny = "ANY".equals(matchMode[0]);
            col.groupBy = groupBy[0];
            if (isNew) app.data().collections.add(col);
            app.commit();
            d.dispose();
            app.refreshAll();
        });
        d.buttons(cancel, save);
        d.showDialog();
    }

    private static JComponent choiceRow(String[] values, String[] labels, String[] holder) {
        UiKit.WrapPanel wp = new UiKit.WrapPanel(6, 6);
        UiKit.Chip[] chips = new UiKit.Chip[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            chips[i] = UiKit.chip(labels[i], Theme.ACCENT, values[i].equals(holder[0]), () -> {
                holder[0] = values[idx];
                for (int j = 0; j < chips.length; j++) chips[j].setSelectedState(values[j].equals(holder[0]));
            });
            wp.add(chips[i]);
        }
        return wp;
    }

    // ------------------------------------------------------------ 媒体库

    public static void showLibraryManager(Window owner, MainFrame app) {
        UiKit.DarkDialog d = new UiKit.DarkDialog(owner, "媒体库管理", 760, 480);
        JPanel host = new JPanel(new BorderLayout(0, 10));
        host.setOpaque(false);
        d.body().add(host, BorderLayout.CENTER);

        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            host.removeAll();
            UiKit.ScrollColumn list = UiKit.scrollColumn();
            if (app.data().libraries.isEmpty()) {
                list.add(UiKit.label("还没有媒体库。添加一个视频文件夹开始使用。", 12f, Theme.MUTED));
            }
            for (Library lib : app.data().libraries) {
                boolean online = app.libs().online(lib);
                UiKit.RoundedPanel card = new UiKit.RoundedPanel(10,
                        Theme.alpha(Theme.SURFACE_2, 200), Theme.LINE);
                card.setLayout(new BorderLayout(8, 0));
                card.setBorder(new EmptyBorder(10, 12, 10, 12));
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 92));
                card.setAlignmentX(LEFT_ALIGNMENT);

                JPanel text = new JPanel();
                text.setOpaque(false);
                text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
                JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
                titleRow.setOpaque(false);
                titleRow.setAlignmentX(LEFT_ALIGNMENT);
                titleRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
                titleRow.add(UiKit.label(lib.name, 13f, Theme.TEXT, true));
                titleRow.add(UiKit.pill(online ? "在线" : "离线", online ? Theme.OK : Theme.WARN,
                        Theme.alpha(online ? Theme.OK : Theme.WARN, 42)));
                titleRow.add(UiKit.label(app.data().videosOfLibrary(lib.id).size() + " 个视频", 11f, Theme.MUTED));
                text.add(titleRow);
                String path = online ? lib.rootPath : (lib.rootPath + "（未连接）");
                JLabel p = UiKit.label(path, 10.5f, Theme.MUTED);
                p.setToolTipText(path);
                p.setAlignmentX(LEFT_ALIGNMENT);
                text.add(p);
                String serial = (lib.volumeSerial == null || lib.volumeSerial.isEmpty()) ? "未记录" : lib.volumeSerial;
                JLabel serialLabel = UiKit.label("卷序列号 " + serial + " · 更换盘符后可自动找回", 10f,
                        Theme.alpha(Theme.MUTED, 190));
                serialLabel.setAlignmentX(LEFT_ALIGNMENT);
                text.add(serialLabel);
                card.add(text, BorderLayout.CENTER);

                JPanel ops = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
                ops.setOpaque(false);
                UiKit.FlatButton scan = UiKit.ghost("刷新").compact();
                scan.setFont(Theme.font(11f));
                scan.addActionListener(e -> {
                    if (!app.libs().online(lib)) {
                        UiKit.info(d, "不在线", "这个媒体库当前不可用，请先连接硬盘或重新定位。");
                        return;
                    }
                    d.dispose();
                    app.scanInto(lib, false);
                });
                UiKit.FlatButton locate = UiKit.ghost("重新定位").compact();
                locate.setFont(Theme.font(11f));
                locate.addActionListener(e -> {
                    d.dispose();
                    app.relocateLibrary(lib);
                });
                UiKit.FlatButton del = UiKit.ghost("移除").compact();
                del.setFont(Theme.font(11f));
                del.addActionListener(e -> {
                    app.removeLibrary(lib);
                    refresh[0].run();
                });
                ops.add(scan);
                ops.add(locate);
                ops.add(del);
                card.add(ops, BorderLayout.EAST);
                list.add(card);
                list.add(Box.createVerticalStrut(8));
            }
            JScrollPane sp = UiKit.scroll(list);
            host.add(sp, BorderLayout.CENTER);

            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            UiKit.FlatButton add = UiKit.primary("+ 添加媒体库").compact();
            add.addActionListener(e -> {
                d.dispose();
                app.addLibraryFlow();
            });
            bottom.add(add, BorderLayout.WEST);
            host.add(bottom, BorderLayout.SOUTH);
            host.revalidate();
            host.repaint();
        };
        refresh[0].run();

        UiKit.FlatButton close = UiKit.ghost("关闭");
        close.addActionListener(e -> d.dispose());
        d.buttons(close);
        d.showDialog();
    }

    // ------------------------------------------------------------ 文件夹标签规则

    /** 文件夹标签规则列表：查看状态、删除规则（已打上的标签不受影响）。 */
    public static void showFolderRules(Window owner, MainFrame app) {
        UiKit.DarkDialog d = new UiKit.DarkDialog(owner, "文件夹标签规则", 780, 520);
        JPanel list = UiKit.column();
        list.setBorder(new EmptyBorder(2, 2, 8, 2));
        JScrollPane sp = UiKit.scroll(list);
        sp.setBorder(BorderFactory.createLineBorder(Theme.LINE));

        JLabel tip = UiKit.html("规则的含义：记住某个文件夹该带哪些标签，之后移进这个文件夹的视频会自动补上。\n"
                + "文件夹被改名或删除后规则自动失效（不再套用），已经打在视频上的标签不会被清除。",
                11f, Theme.MUTED, false, 700);

        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            list.removeAll();
            if (app.data().folderRules.isEmpty()) {
                JPanel empty = UiKit.column();
                empty.setBorder(new EmptyBorder(30, 10, 30, 10));
                JLabel t = UiKit.label("还没有文件夹标签规则", 13f, Theme.TEXT_2, true);
                JLabel m = UiKit.muted("在文件夹浏览页右键文件夹 →「给此文件夹打标…」并勾选“记住”。", 11f);
                t.setAlignmentX(0f);
                m.setAlignmentX(0f);
                empty.add(t);
                empty.add(Box.createVerticalStrut(6));
                empty.add(m);
                list.add(empty);
            }
            for (FolderTagRule r : new ArrayList<>(app.data().folderRules)) {
                list.add(ruleRow(d, app, r, () -> refresh[0].run()));
                list.add(Box.createVerticalStrut(8));
            }
            list.revalidate();
            list.repaint();
        };
        refresh[0].run();

        d.body().add(tip, BorderLayout.NORTH);
        d.body().add(sp, BorderLayout.CENTER);
        UiKit.FlatButton close = UiKit.ghost("关闭");
        close.addActionListener(e -> d.dispose());
        d.buttons(close);
        d.showDialog();
    }

    private static JComponent ruleRow(UiKit.DarkDialog owner, MainFrame app, FolderTagRule r, Runnable refresh) {
        UiKit.RoundedPanel card = new UiKit.RoundedPanel(10, Theme.alpha(Theme.SURFACE_2, 210), Theme.LINE);
        card.setLayout(new BorderLayout(12, 0));
        card.setBorder(new EmptyBorder(10, 12, 10, 12));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));
        card.setAlignmentX(0f);

        Library lib = app.data().library(r.libId);
        StringBuilder tags = new StringBuilder();
        if (r.l1 != null && !r.l1.isEmpty()) tags.append(app.data().tagName(r.l1)).append(' ');
        if (r.l2 != null && !r.l2.isEmpty()) tags.append(app.data().tagName(r.l2)).append(' ');
        for (String id : r.l3) tags.append(app.data().tagName(id)).append(' ');
        String tagText = tags.length() == 0 ? "（未设置标签）" : tags.toString().trim();

        JPanel text = UiKit.column();
        JLabel title = UiKit.label((lib == null ? "未知媒体库" : lib.name)
                + (r.includeSubfolders ? " · 含子文件夹" : " · 仅本层"), 12f, Theme.TEXT, true);
        JLabel path = UiKit.label(r.dir == null || r.dir.isEmpty() ? "（媒体库根目录）" : r.dir, 11f, Theme.MUTED);
        JLabel tagsLabel = UiKit.label("标签：" + tagText, 11f, Theme.ACCENT_HI);
        title.setAlignmentX(0f);
        path.setAlignmentX(0f);
        tagsLabel.setAlignmentX(0f);
        text.add(title);
        text.add(Box.createVerticalStrut(3));
        text.add(path);
        text.add(Box.createVerticalStrut(3));
        text.add(tagsLabel);
        card.add(text, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JLabel state = UiKit.label(r.expired ? "已失效" : "生效中", 11f, r.expired ? Theme.WARN : Theme.OK, true);
        UiKit.FlatButton del = UiKit.ghost("删除规则").compact();
        del.addActionListener(e -> {
            if (!UiKit.confirm(owner, "删除文件夹标签规则",
                    "只停止“以后移入的视频自动套用”，已经打在视频上的标签不会改变。\n\n继续？", "删除")) return;
            app.data().folderRules.remove(r);
            app.commit();
            app.refreshAll();
            refresh.run();
        });
        right.add(state);
        right.add(del);
        card.add(right, BorderLayout.EAST);
        return card;
    }

    // ------------------------------------------------------------ 设置

    public static void showSettings(Window owner, MainFrame app) {
        UiKit.DarkDialog d = new UiKit.DarkDialog(owner, "设置", 760, 500);
        UiKit.Form form = new UiKit.Form();

        String bg = app.data().settings.bgImage;
        JLabel bgPath = UiKit.label(bg == null || bg.isEmpty() ? "当前：默认深色渐变" : "当前：" + bg,
                11f, Theme.MUTED);
        JPanel bgRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bgRow.setOpaque(false);
        UiKit.FlatButton pick = UiKit.primary("选择图片…").compact();
        pick.addActionListener(e -> {
            File f = UiKit.chooseImage(d);
            if (f == null) return;
            try {
                Path dir = Store.appDir();
                Files.createDirectories(dir);
                String ext = f.getName().toLowerCase();
                ext = ext.substring(ext.lastIndexOf('.'));
                Path target = dir.resolve("background" + ext);
                Files.copy(f.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
                app.data().settings.bgImage = target.toString();
                app.applyBackground();
                app.commit();
                bgPath.setText("当前：" + target);
            } catch (Exception ex) {
                UiKit.info(d, "设置失败", String.valueOf(ex.getMessage()));
            }
        });
        UiKit.FlatButton reset = UiKit.ghost("恢复默认").compact();
        reset.addActionListener(e -> {
            app.data().settings.bgImage = "";
            app.applyBackground();
            app.commit();
            bgPath.setText("当前：默认深色渐变");
        });
        bgRow.add(pick);
        bgRow.add(reset);
        form.add("界面背景", bgRow);
        form.add("", bgPath);
        form.hint("建议使用深色或低对比度图片，配合下方遮罩强度可获得最佳可读性。");

        UiKit.MiniSlider dim = new UiKit.MiniSlider(0, 100, app.data().settings.bgDim);
        dim.setPreferredSize(new Dimension(320, 24));
        JLabel dimValue = UiKit.label(app.data().settings.bgDim + "%", 11f, Theme.MUTED);
        dim.onChange(() -> {
            app.data().settings.bgDim = dim.getValue();
            dimValue.setText(dim.getValue() + "%");
            app.applyBackground();
        });
        JPanel dimRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        dimRow.setOpaque(false);
        dimRow.add(dim);
        dimRow.add(dimValue);
        form.add("背景遮罩强度", dimRow);

        // ---- 启动自动同步
        final UiKit.Chip[] autoSyncChip = new UiKit.Chip[1];
        autoSyncChip[0] = UiKit.chip("启动时自动同步媒体库（推荐）", Theme.ACCENT,
                app.data().settings.autoSyncOnStart, () -> {
                    boolean next = !app.data().settings.autoSyncOnStart;
                    app.data().settings.autoSyncOnStart = next;
                    autoSyncChip[0].setSelectedState(next);
                    app.commit();
                });
        JPanel syncRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        syncRow.setOpaque(false);
        syncRow.add(autoSyncChip[0]);
        form.add("文件同步", syncRow);
        form.hint("打开软件时自动扫描全部在线媒体库：移动/改名的视频更新到新位置（标签保留），"
                + "已删除的记录会被清理；不在线的硬盘一律跳过，标签不会丢。");

        // ---- 每排数量（窗口 / 最大化 各自一套）
        JPanel colsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        colsRow.setOpaque(false);
        colsRow.add(colsStepper(app, false));
        colsRow.add(colsStepper(app, true));
        form.add("每排数量", colsRow);
        form.hint("卡片宽度会按可用宽度自动计算，换显示器/改缩放后不用再手动调。"
                + "默认窗口模式每排 4 个、最大化每排 5 个；窗口很窄时会自动减少。");

        JPanel manageRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        manageRow.setOpaque(false);
        UiKit.FlatButton libs = UiKit.ghost("媒体库管理").compact();
        libs.addActionListener(e -> showLibraryManager(d, app));
        UiKit.FlatButton tags = UiKit.ghost("标签管理").compact();
        tags.addActionListener(e -> {
            d.dispose();
            app.showTagManagerPage();
        });
        UiKit.FlatButton cols = UiKit.ghost("大类管理").compact();
        cols.addActionListener(e -> showCollectionManager(d, app));
        UiKit.FlatButton rules = UiKit.ghost("文件夹标签规则").compact();
        rules.setToolTipText("查看/删除“移入这个文件夹自动套用标签”的规则");
        rules.addActionListener(e -> showFolderRules(d, app));
        manageRow.add(libs);
        manageRow.add(tags);
        manageRow.add(cols);
        manageRow.add(rules);
        form.add("数据管理", manageRow);

        // ---- 导出 / 导入（换电脑、换 U 盘时带全部标签与记录）
        JPanel transferRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        transferRow.setOpaque(false);
        UiKit.FlatButton export = UiKit.primary("导出全部数据…").compact();
        export.setToolTipText("把标签、媒体库、视频记录、大类导出成一个 json，可拷到别的电脑");
        export.addActionListener(e -> app.exportDataFlow());
        UiKit.FlatButton importBtn = UiKit.ghost("导入数据…").compact();
        importBtn.setToolTipText("选择导出的 json，可合并进本机或替换本机（替换前备份）");
        importBtn.addActionListener(e -> app.importDataFlow());
        transferRow.add(export);
        transferRow.add(importBtn);
        form.add("携带 / 恢复", transferRow);
        form.hint("换电脑或插同一个 U 盘：先「导出全部数据」，到新机器后「导入数据」，"
                + "选「合并进本机」即可恢复标签、媒体库和大类；导入只读源文件，不会改动它。");

        long dataSize = 0;
        try {
            if (Files.isRegularFile(app.store().file())) dataSize = Files.size(app.store().file());
        } catch (Exception ignored) {
        }
        JLabel dataPath = UiKit.label("数据文件：" + app.store().file()
                + (dataSize > 0 ? "（" + formatSize(dataSize) + "）" : ""), 11f, Theme.MUTED);
        JPanel dataRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        dataRow.setOpaque(false);
        UiKit.FlatButton openDir = UiKit.ghost("打开数据目录").compact();
        openDir.addActionListener(e -> {
            try {
                File dir = app.store().file().getParent().toFile();
                if (java.awt.Desktop.isDesktopSupported()) java.awt.Desktop.getDesktop().open(dir);
            } catch (Exception ex) {
                UiKit.info(d, "打开失败", String.valueOf(ex.getMessage()));
            }
        });
        UiKit.FlatButton clearThumbs = UiKit.ghost("清理缩略图缓存").compact();
        clearThumbs.addActionListener(e -> {
            if (!UiKit.confirm(d, "清理缓存", "只会删除缩略图缓存，不影响标签与视频文件。继续？", "清理")) return;
            try {
                Path dir = Thumbs.defaultCacheDir();
                if (Files.isDirectory(dir)) {
                    Files.list(dir).forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                        }
                    });
                }
                UiKit.info(d, "已清理", "缩略图缓存已清理，重新打开视频列表会按需重新生成。");
            } catch (Exception ex) {
                UiKit.info(d, "清理失败", String.valueOf(ex.getMessage()));
            }
        });
        dataRow.add(openDir);
        dataRow.add(clearThumbs);
        form.add("", dataRow);
        form.add("", dataPath);
        form.hint("标签数据保存在本机。移动硬盘换盘符后会自动通过卷序列号找回，标签无需重新整理。\n"
                + "数据位置：exe 版在 dist\\VideoTag\\data；开发版/便携版在程序目录的 data；"
                + "普通 jar 版在 %APPDATA%\\VideoTag。缩略图缓存在同目录 thumbs 下，不写入 catalog.json。");

        String thumbState = Thumbs.hasFfmpeg()
                ? "已启用（" + Thumbs.ffmpegSource() + "）"
                : "未检测到 ffmpeg，使用占位图（可把 ffmpeg.exe 放到程序目录 app\\ffmpeg\\ 或 PATH 中）";
        JLabel about = UiKit.html("VideoTag · 视频标签管理器\n"
                + "只读式管理：不会自动改名、移动或删除任何视频文件；所有文件操作都需要你确认。\n"
                + "缩略图：" + thumbState + "\n"
                + "第三方组件：FFmpeg（GPLv3，独立程序，仅以子进程调用抽帧生成缩略图；"
                + "许可证见 app\\ffmpeg\\LICENSE.txt，可自行删除该目录改用系统 PATH 中的 ffmpeg）",
                11f, Theme.MUTED, false, 660);
        form.add("", about);

        JScrollPane sp = UiKit.scroll(form);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(sp, BorderLayout.CENTER);
        d.body().add(wrap, BorderLayout.CENTER);

        UiKit.FlatButton close = UiKit.primary("完成");
        close.addActionListener(e -> {
            app.commit();
            app.saveNow();
            d.dispose();
        });
        d.buttons(close);
        d.showDialog();
    }

    /** 「窗口模式 / 最大化 每排 N 个」的加减控件。 */
    private static JComponent colsStepper(MainFrame app, boolean maximize) {
        final int[] holder = {maximize ? app.data().settings.gridColsMax : app.data().settings.gridColsWindow};
        JLabel value = UiKit.label(holder[0] + " 个", 12f, Theme.TEXT, true);
        value.setHorizontalAlignment(JLabel.CENTER);
        value.setPreferredSize(new Dimension(46, 26));

        UiKit.FlatButton minus = UiKit.ghost("－").compact();
        minus.setToolTipText("减少一个");
        minus.addActionListener(e -> applyCols(app, maximize, holder, value, -1));
        UiKit.FlatButton plus = UiKit.ghost("＋").compact();
        plus.setToolTipText("增加一个");
        plus.addActionListener(e -> applyCols(app, maximize, holder, value, 1));

        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setOpaque(false);
        p.add(UiKit.label(maximize ? "最大化" : "窗口模式", 11f, Theme.MUTED));
        p.add(minus);
        p.add(value);
        p.add(plus);
        return p;
    }

    private static void applyCols(MainFrame app, boolean maximize, int[] holder, JLabel value, int delta) {
        int next = Math.max(2, Math.min(10, holder[0] + delta));
        if (next == holder[0]) return;
        holder[0] = next;
        if (maximize) app.data().settings.gridColsMax = next;
        else app.data().settings.gridColsWindow = next;
        value.setText(next + " 个");
        app.commit();
        app.relayoutCards();
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024L * 1024L) return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private static final float LEFT_ALIGNMENT = 0f;
}
