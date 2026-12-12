package com.feinanshu.duiyucompiler;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.Editable;
import android.text.Layout;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.feinanshu.duiyucompiler.build.Apk;
import com.feinanshu.duiyucompiler.build.Toolkit;
import com.feinanshu.duiyucompiler.build.Ax;

import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.io.InputStream;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.io.ByteArrayInputStream;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private static final int C_BG = 0xFFFCFDFF;
    private static final int C_BAR = 0xFFE8F5FC;
    private static final int C_LINE = 0xFFA4C1D7;
    private static final int C_TXT2 = 0xFF3A526C;
    private static final int C_TXT = 0xFF122337;
    private static final int C_ACCENT = 0xFF4691DC;
    private static final int C_ACCENT_D = 0xFF1B64BF;
    private static final int C_TOP = 0xFF4E9AF5;
    private static final int C_CARD = 0xFFFFFFFF;
    private static final int C_RED = 0xFFE61744;

    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private static final String PREFS = "duiyu_compiler";
    private static final String KEY_BASE = "base_dir";

    private FrameLayout content;
    private TextView titleView;
    private TextView backView;
    private TextView actionView;

    private final ArrayList<Runnable> history = new ArrayList<>();
    private Runnable currentPage;
    private View.OnClickListener backOverride;

    private List<Engine.Seg> segs;
    private File currentProject;
    private ViewGroup previewHost;
    private Map<String, View> ids;
    private Engine.Js js;

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildRoot();
        String base = prefs.getString(KEY_BASE, null);
        if (base == null) {
            openPage(dirPage(Environment.getExternalStorageDirectory()));
        } else {
            openPage(homePage());
        }
    }

    private void buildRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);

        FrameLayout header = new FrameLayout(this);
        GradientDrawable hb = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{C_TOP, C_ACCENT});
        header.setBackgroundDrawable(hb);

        backView = label("‹", 24, C_CARD, false);
        backView.setGravity(Gravity.CENTER);
        backView.setOnClickListener(v -> triggerBack());
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(44), MATCH);
        blp.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
        header.addView(backView, blp);

        titleView = label("", 16, C_CARD, true);
        titleView.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(MATCH, MATCH);
        tlp.leftMargin = dp(46);
        tlp.rightMargin = dp(46);
        header.addView(titleView, tlp);

        actionView = label("", 13, C_CARD, true);
        actionView.setGravity(Gravity.CENTER);
        actionView.setPadding(dp(8), 0, dp(8), 0);
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(WRAP, MATCH);
        alp.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
        header.addView(actionView, alp);

        root.addView(header, new LinearLayout.LayoutParams(MATCH, dp(50)));

        content = new FrameLayout(this);
        content.setBackgroundColor(C_BG);
        root.addView(content, new LinearLayout.LayoutParams(MATCH, 0, 1));

        setContentView(root);
    }

    private void setHeader(String title, boolean showBack, String action, View.OnClickListener click) {
        backOverride = null;
        titleView.setText(title);
        backView.setVisibility(showBack ? View.VISIBLE : View.INVISIBLE);
        if (action == null || action.length() == 0) {
            actionView.setVisibility(View.GONE);
            actionView.setOnClickListener(null);
        } else {
            actionView.setVisibility(View.VISIBLE);
            actionView.setText(action);
            actionView.setOnClickListener(click);
        }
    }

    private void openPage(Runnable page) {
        if (currentPage != null) {
            history.add(currentPage);
        }
        currentPage = page;
        page.run();
    }

    private void reload(Runnable page) {
        currentPage = page;
        page.run();
    }

    private void deleteTree(File f) {
        if (f == null || !f.exists()) {
            return;
        }
        File[] fs = f.listFiles();
        if (fs != null) {
            for (File k : fs) {
                deleteTree(k);
            }
        }
        f.delete();
    }

    private void confirmDelete(String what, final Runnable ok) {
        new AlertDialog.Builder(this)
                .setTitle("删除" + what + "？")
                .setMessage("删掉就找不回来了。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, w) -> ok.run())
                .show();
    }

    private boolean dropSegment(File src, String name) {
        String text = readText(src);
        String[] kinds = {"file", "web", "java"};
        int lineStart = 0;
        while (lineStart <= text.length()) {
            int nl = text.indexOf('\n', lineStart);
            int lineEnd = nl < 0 ? text.length() : nl;
            String t = text.substring(lineStart, lineEnd).trim();
            for (String k : kinds) {
                String head = "[[" + k + ":" + name;
                if (t.startsWith(head) && t.endsWith("]]") && (t.length() == head.length() + 2 || t.charAt(head.length()) == ':')) {
                    String close = "[[/" + k + "]]";
                    int c = text.indexOf(close, lineEnd);
                    if (c < 0) {
                        toast("这一段没写结尾 " + close);
                        return false;
                    }
                    int after = c + close.length();
                    while (after < text.length() && (text.charAt(after) == '\n' || text.charAt(after) == '\r')) {
                        after++;
                    }
                    String before = text.substring(0, lineStart);
                    while (before.endsWith("\n\n")) {
                        before = before.substring(0, before.length() - 1);
                    }
                    saveSource(src, before + text.substring(after));
                    return true;
                }
            }
            if (nl < 0) {
                break;
            }
            lineStart = nl + 1;
        }
        return false;
    }

    private void triggerBack() {
        if (backOverride != null) {
            backOverride.onClick(null);
        } else {
            goBack();
        }
    }

    private void hideKeyboard() {
        View v = getCurrentFocus();
        if (v != null) {
            InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) {
                im.hideSoftInputFromWindow(v.getWindowToken(), 0);
            }
        }
    }

    private void goBack() {
        hideKeyboard();
        if (!history.isEmpty()) {
            currentPage = history.remove(history.size() - 1);
            currentPage.run();
        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        triggerBack();
    }

    private void showPage(View v) {
        content.removeAllViews();
        content.addView(v, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    private ScrollView pageScroll() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(C_BG);
        sv.setFillViewport(true);
        return sv;
    }

    private LinearLayout pageColumn() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(8), dp(10), dp(8), dp(18));
        return col;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable bg(int color, int radius, int stroke, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke > 0) {
            d.setStroke(dp(stroke), strokeColor);
        }
        return d;
    }

    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.SANS_SERIF, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    private TextView primaryBtn(String s, View.OnClickListener click) {
        TextView t = label(s, 15, C_CARD, true);
        t.setGravity(Gravity.CENTER);
        t.setBackgroundDrawable(bg(C_ACCENT, 2, 2, C_ACCENT_D));
        t.setClickable(true);
        t.setOnClickListener(click);
        return t;
    }

    private TextView plainBtn(String s, View.OnClickListener click) {
        TextView t = label(s, 14, C_TXT2, true);
        t.setGravity(Gravity.CENTER);
        t.setBackgroundDrawable(bg(C_CARD, 2, 2, C_LINE));
        t.setClickable(true);
        t.setOnClickListener(click);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundDrawable(bg(C_CARD, 2, 2, C_LINE));
        c.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(6);
        c.setLayoutParams(lp);
        return c;
    }

    private View hline() {
        View v = new View(this);
        v.setBackgroundColor(C_LINE);
        return v;
    }

    private void showPageWithBottom(View main, View bottom) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(C_BG);
        wrap.addView(main, new LinearLayout.LayoutParams(MATCH, 0, 1));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(C_BAR);
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        bar.addView(bottom, new LinearLayout.LayoutParams(MATCH, dp(42)));
        wrap.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));

        showPage(wrap);
    }

    private boolean hasStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void askStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Exception e2) {
                    toast("请到系统设置里打开本应用的文件访问权限");
                }
            }
        } else {
            requestPermissions(new String[]{
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1001);
        }
    }

    private Runnable dirPage(final File dir) {
        return () -> {
            setHeader("选择项目位置", !history.isEmpty(), "编译", v -> compileStub());

            ScrollView sv = pageScroll();
            LinearLayout col = pageColumn();

            col.addView(label("请选择项目放置的位置", 15, C_TXT, true),
                    new LinearLayout.LayoutParams(MATCH, WRAP));

            TextView path = label(dir.getAbsolutePath(), 11, C_TXT2, false);
            path.setPadding(0, dp(4), 0, dp(8));
            col.addView(path, new LinearLayout.LayoutParams(MATCH, WRAP));

            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));

            if (!hasStorage()) {
                LinearLayout warn = card();
                warn.addView(label("还没有文件访问权限，无法读取整个设备。", 13, C_TXT, false),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
                TextView go = plainBtn("去授权", v -> askStorage());
                LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(MATCH, dp(40));
                glp.topMargin = dp(8);
                warn.addView(go, glp);
                col.addView(warn);
                showPageWithBottom(wrapScroll(col), primaryBtn("刷新", v -> currentPage.run()));
                return;
            }

            File[] list = dir.listFiles();
            ArrayList<File> dirs = new ArrayList<>();
            if (list != null) {
                for (File f : list) {
                    if (f.isDirectory() && !f.getName().startsWith(".")) {
                        dirs.add(f);
                    }
                }
            }
            dirs.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

            File parent = dir.getParentFile();
            if (parent != null) {
                LinearLayout row = card();
                row.addView(label("↰  ..", 14, C_TXT2, false), new LinearLayout.LayoutParams(MATCH, WRAP));
                row.setOnClickListener(v -> openPage(dirPage(parent)));
                col.addView(row);
            }

            if (dirs.isEmpty()) {
                col.addView(label("这里没有子文件夹", 12, C_TXT2, false),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
            }

            for (File d : dirs) {
                LinearLayout row = card();
                row.addView(label("📁  " + d.getName(), 14, C_TXT, false),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
                row.setOnClickListener(v -> openPage(dirPage(d)));
                col.addView(row);
            }

            String b = prefs.getString(KEY_BASE, "");
            if (b.length() > 0) {
                TextView cur = label("当前已选定：" + b, 11, C_ACCENT_D, false);
                cur.setPadding(dp(2), dp(10), 0, 0);
                col.addView(cur, new LinearLayout.LayoutParams(MATCH, WRAP));
            }

            showPageWithBottom(wrapScroll(col), primaryBtn("在这里创建", v -> {
                prefs.edit().putString(KEY_BASE, dir.getAbsolutePath()).apply();
                toast("项目位置已设为 " + dir.getAbsolutePath());
                history.clear();
                openPage(homePage());
            }));
        };
    }

    private View wrapScroll(View inner) {
        ScrollView sv = pageScroll();
        sv.addView(inner, new FrameLayout.LayoutParams(MATCH, WRAP));
        return sv;
    }

    private File baseDir() {
        return new File(prefs.getString(KEY_BASE, Environment.getExternalStorageDirectory().getAbsolutePath()));
    }

    private File iconTarget = null;

    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 7712) {
            if (res == RESULT_OK && data != null && data.getData() != null) {
                importSourceFile(data.getData());
            }
            return;
        }
        if (req != 7711 || res != RESULT_OK || data == null || data.getData() == null || iconTarget == null) {
            return;
        }
        try {
            java.io.InputStream in = getContentResolver().openInputStream(data.getData());
            File out = new File(iconTarget, "icon.png");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                fo.write(buf, 0, n);
            }
            in.close();
            fo.close();
            String[] cf = projectConf(iconTarget);
            StringBuilder sb = new StringBuilder();
            sb.append("name=").append(cf[0]).append('\n');
            sb.append("pkg=").append(cf[1]).append('\n');
            sb.append("ver=").append(cf[2]).append('\n');
            sb.append("code=").append(cf[3]).append('\n');
            sb.append("icon=icon.png\n");
            writeText(new File(iconTarget, "duiyu.conf"), sb.toString());
            toast("图标已存成 icon.png，重新编译生效");
            openPage(settingsPage(iconTarget));
        } catch (Throwable t) {
            toast("导入失败 " + t);
        }
    }

    private Runnable homePage() {
        return () -> {
            setHeader("堆域编译", false, "编译", v -> compileStub());

            ScrollView sv = pageScroll();
            LinearLayout col = pageColumn();

            col.addView(label("项目", 15, C_TXT, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(label(baseDir().getAbsolutePath(), 11, C_TXT2, false),
                    new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));

            File[] list = baseDir().listFiles();
            ArrayList<File> projects = new ArrayList<>();
            if (list != null) {
                for (File f : list) {
                    if (f.isDirectory() && hasDuyu(f)) {
                        projects.add(f);
                    }
                }
            }
            projects.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

            if (projects.isEmpty()) {
                col.addView(label("还没有项目，点下面新建一个。", 12, C_TXT2, false),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
            }

            for (File p : projects) {
                LinearLayout row = card();
                row.addView(label(p.getName(), 15, C_TXT, true), new LinearLayout.LayoutParams(MATCH, WRAP));
                TextView sub = label(segEntries(p).size() + " 段 · " + duiyuFiles(p).size() + " 文件", 11, C_TXT2, false);
                sub.setPadding(0, dp(2), 0, 0);
                row.addView(sub, new LinearLayout.LayoutParams(MATCH, WRAP));
                row.setOnClickListener(v -> openPage(projectPage(p)));
                row.setOnLongClickListener(v -> {
                    confirmDelete("项目 " + p.getName(), () -> {
                        deleteTree(p);
                        toast("已删除 " + p.getName());
                        reload(homePage());
                    });
                    return true;
                });
                col.addView(row);
            }

            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));

            LinearLayout t1 = card();
            t1.addView(label("AI 连接器", 14, C_TXT, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            t1.addView(label("DeepSeek / 豆包", 11, C_TXT2, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            t1.setOnClickListener(v -> openPage(connectorPage()));
            col.addView(t1);

            LinearLayout t2 = card();
            t2.addView(label("更换项目位置", 14, C_TXT, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            t2.addView(label(baseDir().getAbsolutePath(), 11, C_TXT2, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            t2.setOnClickListener(v -> openPage(dirPage(baseDir())));
            col.addView(t2);

            TextView ver = label("版本 " + version(), 11, C_TXT2, false);
            ver.setPadding(0, dp(14), 0, 0);
            col.addView(ver, new LinearLayout.LayoutParams(MATCH, WRAP));

            showPageWithBottom(wrapScroll(col), primaryBtn("＋  新建 / 导入", v -> projectDialog()));
        };
    }

    private void projectDialog() {
        final String[] items = {"新建本地项目", "从 Git 仓库拉取", "导入已有文件"};
        new AlertDialog.Builder(this).setTitle("＋").setItems(items, (d, w) -> {
            if (w == 0) {
                newProject(baseDir());
            } else if (w == 1) {
                openPage(gitPage());
            } else {
                pickSourceFile();
            }
        }).show();
    }

    private void pickSourceFile() {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("*/*");
        it.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(it, "选择 .duiyu 文件"), 7712);
        } catch (Throwable t) {
            toast("打不开选择器 " + t);
        }
    }

    private void importSourceFile(Uri uri) {
        String fname = "import.duiyu";
        try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (i >= 0) {
                    String dn = c.getString(i);
                    if (dn != null && dn.trim().length() > 0) {
                        fname = dn.trim();
                    }
                }
            }
        } catch (Throwable ignore) {
        }
        if (!fname.toLowerCase().endsWith(".duiyu")) {
            fname = fname + ".duiyu";
        }
        fname = fname.replaceAll("[\\\\/:*?\"<>|]", "_");
        String base = fname.substring(0, fname.length() - 6);
        if (base.length() == 0) {
            base = "duiyu";
        }
        File dir = new File(baseDir(), base);
        int k = 2;
        while (dir.exists()) {
            dir = new File(baseDir(), base + "(" + k + ")");
            k++;
        }
        if (!dir.mkdirs()) {
            toast("创建失败，检查权限");
            return;
        }
        try {
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            java.io.FileOutputStream fo = new java.io.FileOutputStream(new File(dir, fname));
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                fo.write(buf, 0, n);
            }
            in.close();
            fo.close();
        } catch (Throwable t) {
            toast("导入失败 " + t);
            return;
        }
        toast("已导入 " + fname);
        openPage(projectPage(dir));
    }

    private String repoName(String url) {
        String u = url.trim();
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        if (u.endsWith(".git")) {
            u = u.substring(0, u.length() - 4);
        }
        int i = u.lastIndexOf('/');
        String n = i >= 0 ? u.substring(i + 1) : u;
        n = n.replaceAll("[^A-Za-z0-9._-]", "_");
        return n.length() == 0 ? "repo" : n;
    }

    private void flatten(File dir) {
        if (hasDuyu(dir)) {
            return;
        }
        File[] list = dir.listFiles();
        if (list == null) {
            return;
        }
        for (File f : list) {
            if (f.isDirectory() && hasDuyu(f)) {
                File[] inner = f.listFiles();
                if (inner != null) {
                    for (File g : inner) {
                        g.renameTo(new File(dir, g.getName()));
                    }
                }
                deleteTree(f);
                return;
            }
        }
    }

    private Runnable gitPage() {
        return () -> {
            setHeader("从 Git 拉取", true, null, null);
            LinearLayout col = pageColumn();
            final EditText fUrl = field("仓库地址", "https://github.com/用户/仓库");
            final EditText fBr = field("分支，留空自动", "");
            col.addView(label("地址支持 .git 结尾，也支持 https://github.com/用户/仓库", 11, C_TXT2, false),
                    new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(fUrl, lpField());
            col.addView(fBr, lpField());
            col.addView(label("拉下来会删掉 .git 目录，仓库必须含 .duiyu 文件，否则判失败。",
                    11, C_TXT2, false), new LinearLayout.LayoutParams(MATCH, WRAP));

            showPageWithBottom(wrapScroll(col), primaryBtn("开始拉取", v -> {
                final String url = fUrl.getText().toString().trim();
                final String br = fBr.getText().toString().trim();
                if (url.length() == 0) {
                    toast("先填仓库地址");
                    return;
                }
                toast("正在拉取…");
                new Thread(() -> {
                    String err = null;
                    String ok = null;
                    try {
                        File dir = new File(baseDir(), repoName(url));
                        if (dir.exists()) {
                            deleteTree(dir);
                        }
                        dir.mkdirs();
                        org.eclipse.jgit.api.CloneCommand cc = org.eclipse.jgit.api.Git.cloneRepository()
                                .setURI(url)
                                .setDirectory(dir);
                        if (br.length() > 0) {
                            cc.setBranch(br);
                        }
                        org.eclipse.jgit.api.Git g = cc.call();
                        g.close();
                        deleteTree(new File(dir, ".git"));
                        flatten(dir);
                        if (!hasDuyu(dir)) {
                            deleteTree(dir);
                            throw new IllegalStateException("仓库里没有 .duiyu 文件");
                        }
                        ok = dir.getName();
                    } catch (Throwable t) {
                        err = t.getClass().getSimpleName() + ": " + t.getMessage();
                    }
                    final String fe = err;
                    final String fo = ok;
                    runOnUiThread(() -> {
                        if (fe != null) {
                            toast("拉取失败 " + fe);
                        } else {
                            toast("已导入 " + fo);
                            reload(projectPage(new File(baseDir(), fo)));
                        }
                    });
                }).start();
            }));
        };
    }

    private ArrayList<File> duiyuFiles(File dir) {
        ArrayList<File> out = new ArrayList<>();
        File[] list = dir.listFiles();
        if (list == null) {
            return out;
        }
        Arrays.sort(list, (a, b) -> {
            if (a.isDirectory() != b.isDirectory()) {
                return a.isDirectory() ? -1 : 1;
            }
            return a.getName().compareToIgnoreCase(b.getName());
        });
        for (File f : list) {
            if (f.isDirectory()) {
                out.addAll(duiyuFiles(f));
            } else if (f.getName().endsWith(".duiyu")) {
                out.add(f);
            }
        }
        return out;
    }

    private String projectSource(File root) {
        ArrayList<File> all = duiyuFiles(root);
        HashSet<String> refd = new HashSet<>();
        for (File f : all) {
            for (String line : readText(f).split("\n")) {
                String t = line.trim();
                String ref = null;
                boolean global = false;
                if (t.startsWith("[[include:") && t.endsWith("]]")) {
                    ref = t.substring(10, t.length() - 2).trim();
                } else if (t.startsWith("[[import:") && t.endsWith("]]")) {
                    ref = t.substring(9, t.length() - 2).trim();
                    global = true;
                }
                if (ref == null || ref.length() == 0) {
                    continue;
                }
                refd.add(resolveRef(root, f, ref, global).getAbsolutePath());
            }
        }
        StringBuilder sb = new StringBuilder();
        for (File f : all) {
            if (!refd.contains(f.getAbsolutePath())) {
                sb.append(expand(root, f, new ArrayList<File>(), 0)).append('\n');
            }
        }
        if (sb.length() == 0) {
            for (File f : all) {
                sb.append(expand(root, f, new ArrayList<File>(), 0)).append('\n');
            }
        }
        return sb.toString();
    }

    private File resolveRef(File root, File from, String ref, boolean global) {
        String name = ref;
        if (new File(name).getName().indexOf('.') < 0) {
            name = name + ".duiyu";
        }
        if (global) {
            return new File(new File(root, "_global"), name);
        }
        return new File(from.getParentFile(), name);
    }

    private String expand(File root, File f, ArrayList<File> chain, int depth) {
        if (f == null || !f.exists() || depth > 10) {
            return "";
        }
        if (chain.contains(f)) {
            return "";
        }
        chain.add(f);
        StringBuilder out = new StringBuilder();
        StringBuilder tail = new StringBuilder();
        for (String line : readText(f).split("\n")) {
            String t = line.trim();
            String ref = null;
            boolean global = false;
            if (t.startsWith("[[include:") && t.endsWith("]]")) {
                ref = t.substring(10, t.length() - 2).trim();
            } else if (t.startsWith("[[import:") && t.endsWith("]]")) {
                ref = t.substring(9, t.length() - 2).trim();
                global = true;
            }
            if (ref == null || ref.length() == 0) {
                out.append(line).append('\n');
                continue;
            }
            File target = resolveRef(root, f, ref, global);
            if (!target.exists()) {
                out.append("[[file:缺少 ").append(ref).append("]]\n<body>\n<p>引用找不到：").append(ref)
                        .append(global ? "（在 _global 里找）" : "（在同文件夹里找）").append("</p>\n</body>\n[[/file]]\n");
                continue;
            }
            tail.append(expand(root, target, chain, depth + 1));
        }
        chain.remove(f);
        return out.append(tail).toString();
    }

    private boolean hasDuyu(File dir) {
        return !duiyuFiles(dir).isEmpty();
    }

    private ArrayList<String[]> segEntries(File dir) {
        ArrayList<String[]> out = new ArrayList<>();
        for (File f : duiyuFiles(dir)) {
            for (String line : readText(f).split("\n")) {
                String s = line.trim();
                if ((s.startsWith("[[file:") || s.startsWith("[[web:")) && s.endsWith("]]")) {
                    String n = s.startsWith("[[web:")
                            ? s.substring(6, s.length() - 2).trim()
                            : s.substring(7, s.length() - 2).trim();
                    out.add(new String[]{f.getAbsolutePath(), n});
                }
            }
        }
        return out;
    }

    private int countSegments(File f) {
        ArrayList<String> names = segments(f);
        return names.size();
    }

    private ArrayList<String> segments(File f) {
        ArrayList<String> out = new ArrayList<>();
        String text = readText(f);
        for (String line : text.split("\n")) {
            String s = line.trim();
            if (s.startsWith("[[file:") && s.endsWith("]]")) {
                out.add(s.substring(7, s.length() - 2).trim());
            }
        }
        return out;
    }

    private Runnable projectPage(final File dir) {
        return () -> {
            setHeader(dir.getName(), true, "编译", v -> openPage(compilePage(dir)));

            LinearLayout col = pageColumn();
            col.addView(label("项目文件夹", 15, C_TXT, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(label(dir.getAbsolutePath(), 11, C_TXT2, false),
                    new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));

            File[] list = dir.listFiles();
            ArrayList<File> items = new ArrayList<>();
            if (list != null) {
                for (File f : list) {
                    if (f.isDirectory() || f.getName().endsWith(".duiyu")) {
                        items.add(f);
                    }
                }
            }
            items.sort((a, b) -> {
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }
                return a.getName().compareToIgnoreCase(b.getName());
            });

            if (items.isEmpty()) {
                col.addView(label("这个文件夹是空的，下面新建文件。", 12, C_TXT2, false),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
            }

            for (final File f : items) {
                LinearLayout row = card();
                if (f.isDirectory()) {
                    row.addView(label("▸  " + f.getName() + "/", 14, C_TXT, true),
                            new LinearLayout.LayoutParams(MATCH, WRAP));
                    row.addView(label(duiyuFiles(f).size() + " 个源文件", 11, C_TXT2, false),
                            new LinearLayout.LayoutParams(MATCH, WRAP));
                    row.setOnClickListener(v -> openPage(projectPage(f)));
                    row.setOnLongClickListener(v -> {
                        confirmDelete("文件夹 " + f.getName(), () -> {
                            deleteTree(f);
                            reload(projectPage(dir));
                        });
                        return true;
                    });
                } else {
                    row.addView(label("▤  " + f.getName(), 14, C_TXT, false),
                            new LinearLayout.LayoutParams(MATCH, WRAP));
                    row.addView(label(countSegments(f) + " 段 · " + f.length() + " 字节", 11, C_TXT2, false),
                            new LinearLayout.LayoutParams(MATCH, WRAP));
                    row.setOnClickListener(v -> openPage(editorPage(f, null)));
                    row.setOnLongClickListener(v -> {
                        confirmDelete("文件 " + f.getName(), () -> {
                            f.delete();
                            reload(projectPage(dir));
                        });
                        return true;
                    });
                }
                col.addView(row);
            }

            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));

            String[] cfNow = projectConf(dir);
            LinearLayout setCard = card();
            setCard.addView(label("⚙  应用设置", 14, C_TXT, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            setCard.addView(label("桌面名称 " + cfNow[0] + " · 版本 " + cfNow[2], 11, C_TXT2, false),
                    new LinearLayout.LayoutParams(MATCH, WRAP));
            setCard.setOnClickListener(v -> openPage(settingsPage(dir)));
            col.addView(setCard);

            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));
            col.addView(label("界面段", 15, C_TXT, true), new LinearLayout.LayoutParams(MATCH, WRAP));

            ArrayList<String[]> segs2 = segEntries(dir);
            if (segs2.isEmpty()) {
                col.addView(label("还没有任何界面段", 12, C_TXT2, false),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            for (final String[] se : segs2) {
                LinearLayout row = card();
                row.addView(label("▤  " + se[1], 14, C_TXT, false), new LinearLayout.LayoutParams(MATCH, WRAP));
                TextView path = label(new File(se[0]).getName(), 11, C_TXT2, false);
                path.setPadding(0, dp(2), 0, 0);
                row.addView(path, new LinearLayout.LayoutParams(MATCH, WRAP));
                row.setOnClickListener(v -> openPage(editorPage(new File(se[0]), se[1])));
                col.addView(row);
            }

            LinearLayout mk = card();
            mk.addView(label("＋ 新建文件夹", 14, C_TXT, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            mk.setOnClickListener(v -> newFolder(dir));
            col.addView(mk);

            showPageWithBottom(wrapScroll(col), primaryBtn("新建文件", v -> newSourceFile(dir)));
        };
    }

    private Runnable settingsPage(final File dir) {
        return () -> {
            setHeader("应用设置", true, "保存", null);
            String[] cf = projectConf(dir);
            LinearLayout col = pageColumn();
            col.addView(label("这些东西直接写进产物 APK，不用改代码。", 12, C_TXT2, false),
                    new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));

            final EditText fName = field("桌面显示的名字", cf[0]);
            final EditText fPkg = field("包名后缀，小写字母数字", cf[1]);
            final EditText fVer = field("版本名，如 1.0", cf[2]);
            final EditText fCode = field("版本号，整数，升级要加", cf[3]);
            final EditText fIcon = field("图标文件路径，留空用默认", cf[4]);
            fIcon.setTextSize(12);
            col.addView(fName, lpField());
            col.addView(fPkg, lpField());
            col.addView(fVer, lpField());
            col.addView(fCode, lpField());
            col.addView(fIcon, lpField());

            LinearLayout pick = card();
            pick.addView(label("选择本机图片当图标", 14, C_TXT, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            pick.addView(label("从相册或文件里选一张，自动存成项目里的 icon.png", 11, C_TXT2, false),
                    new LinearLayout.LayoutParams(MATCH, WRAP));
            pick.setOnClickListener(v -> {
                iconTarget = dir;
                Intent it = new Intent(Intent.ACTION_GET_CONTENT);
                it.setType("image/*");
                it.addCategory(Intent.CATEGORY_OPENABLE);
                try {
                    startActivityForResult(Intent.createChooser(it, "选图标"), 7711);
                } catch (Throwable t) {
                    toast("这台设备没有图片选择器");
                }
            });
            col.addView(pick);

            TextView tip = label("图标放项目文件夹里就填 icon.png，也可写绝对路径；建议 144×144 的 PNG。改完重新编译才生效。",
                    11, C_TXT2, false);
            tip.setPadding(dp(2), dp(10), dp(2), 0);
            col.addView(tip, new LinearLayout.LayoutParams(MATCH, WRAP));

            showPageWithBottom(wrapScroll(col), primaryBtn("保存设置", v -> {
                StringBuilder sb = new StringBuilder();
                sb.append("name=").append(fName.getText().toString().trim()).append('\n');
                sb.append("pkg=").append(fPkg.getText().toString().trim()).append('\n');
                sb.append("ver=").append(fVer.getText().toString().trim()).append('\n');
                sb.append("code=").append(fCode.getText().toString().trim()).append('\n');
                sb.append("icon=").append(fIcon.getText().toString().trim()).append('\n');
                writeText(new File(dir, "duiyu.conf"), sb.toString());
                toast("已保存，重新编译生效");
                reload(projectPage(dir));
            }));
        };
    }

    private void newFolder(final File dir) {
        EditText et = new EditText(this);
        et.setHint("文件夹名");
        et.setTextSize(15);
        new AlertDialog.Builder(this)
                .setTitle("新建文件夹")
                .setView(et)
                .setNegativeButton("取消", null)
                .setPositiveButton("创建", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.length() == 0) {
                        toast("名字不能为空");
                        return;
                    }
                    File f = new File(dir, name);
                    if (!f.exists() && !f.mkdirs()) {
                        toast("创建失败，检查权限");
                        return;
                    }
                    reload(projectPage(dir));
                })
                .show();
    }

    private void newSourceFile(final File dir) {
        EditText et = new EditText(this);
        et.setHint("文件名，如 ui.duiyu");
        et.setText("page.duiyu");
        et.setTextSize(15);
        new AlertDialog.Builder(this)
                .setTitle("新建源文件")
                .setView(et)
                .setNegativeButton("取消", null)
                .setPositiveButton("创建", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.length() == 0) {
                        toast("名字不能为空");
                        return;
                    }
                    if (!name.endsWith(".duiyu")) {
                        name = name + ".duiyu";
                    }
                    File f = new File(dir, name);
                    if (f.exists()) {
                        toast("已经有这个文件了");
                        return;
                    }
                    writeText(f, "[[file:" + name.replace(".duiyu", "") + "]]\n<body>\n  <h1>新页面</h1>\n</body>\n<style>\nbody { color:#122337; font-size:15px; }\nh1 { color:#1B64BF; font-size:22px; }\n</style>\n[[/file]]\n");
                    openPage(editorPage(f, null));
                })
                .show();
    }

    private Runnable editorPage(final File src, final String gotoName) {
        return () -> {
            final File projectDir = src.getParentFile();
            String text = readText(src);
            final String[] original = new String[]{text};

            setHeader(src.getName(), true, "编译", v -> openPage(compilePage(projectDir)));

            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setBackgroundColor(C_BG);

            final CodeEditor ed = new CodeEditor(this);
            ed.setText(text);
            Highlighter.apply(ed.getText());
            ed.setBackgroundDrawable(bg(C_CARD, 2, 2, C_LINE));

            final ScrollView esc = new ScrollView(this);
            esc.setFillViewport(true);
            esc.setBackgroundColor(C_BG);
            esc.addView(ed, new android.widget.FrameLayout.LayoutParams(MATCH, WRAP));
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(MATCH, 0, 1);
            elp.setMargins(dp(6), dp(6), dp(6), dp(6));
            wrap.addView(esc, elp);

            final Runnable hl = () -> Highlighter.apply(ed.getText());
            ed.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                }

                public void onTextChanged(CharSequence s, int a, int b, int c) {
                }

                public void afterTextChanged(Editable s) {
                    ed.removeCallbacks(hl);
                    ed.postDelayed(hl, 200);
                }
            });

            LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setBackgroundColor(C_BAR);
            bar.setPadding(dp(6), dp(6), dp(6), dp(6));

            TextView b0 = plainBtn("AI", v -> aiAssist(ed, src));
            LinearLayout.LayoutParams p0 = new LinearLayout.LayoutParams(0, dp(42), 1);
            p0.rightMargin = dp(6);
            bar.addView(b0, p0);

            TextView b1 = plainBtn("保存", v -> {
                saveSource(src, ed.getText().toString());
                original[0] = ed.getText().toString();
            });
            TextView b2 = primaryBtn("保存并继续", v -> {
                saveSource(src, ed.getText().toString());
                original[0] = ed.getText().toString();
                toast("已保存，继续写");
            });
            TextView b3 = label("退出不保存", 14, C_RED, true);
            b3.setGravity(Gravity.CENTER);
            b3.setBackgroundDrawable(bg(C_CARD, 2, 2, C_RED));
            b3.setClickable(true);
            b3.setOnClickListener(v -> quitEditor(ed, original));

            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, dp(42), 1);
            p1.rightMargin = dp(6);
            bar.addView(b1, p1);
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(42), 1);
            p2.rightMargin = dp(6);
            bar.addView(b2, p2);
            bar.addView(b3, new LinearLayout.LayoutParams(0, dp(42), 1));

            wrap.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));
            showPage(wrap);

            backOverride = v -> quitEditor(ed, original);

            if (gotoName != null) {
                int hit = -1;
                String all = ed.getText().toString();
                String[] kinds = {"[[file:", "[[web:", "[[java:"};
                for (String k : kinds) {
                    int off2 = all.indexOf(k + gotoName);
                    if (off2 >= 0) {
                        hit = off2;
                        break;
                    }
                }
                final int idx = hit;
                if (idx >= 0) {
                    final int target = idx;
                    ed.post(() -> {
                        int line = ed.gotoOffset(target);
                        Layout gl = ed.getLayout();
                        if (gl != null && line >= 0) {
                            esc.smoothScrollTo(0, gl.getLineTop(line));
                        }
                    });
                }
            }
        };
    }

    private void saveSource(File src, String s) {
        writeText(src, s);
        toast("已保存");
    }

    private void quitEditor(CodeEditor ed, String[] original) {
        hideKeyboard();
        if (ed.getText().toString().equals(original[0])) {
            goBack();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("还没保存")
                .setMessage("这次的修改要丢掉吗？")
                .setNegativeButton("继续写", null)
                .setPositiveButton("丢掉并退出", (d, w) -> goBack())
                .show();
    }

    private void compileStub() {
        toast("先打开一个项目，再点编译");
    }

    private Runnable compilePage(final File projectDir) {
        return () -> {
            currentProject = projectDir;
            setHeader("编译", true, "再编一次", v -> openPage(compilePage(projectDir)));

            LinearLayout col = pageColumn();
            TextView head = label("正在编译…", 15, C_TXT, true);
            TextView step = label("第一次编译要先解出工具链，会慢一些", 12, C_TXT2, false);
            step.setPadding(0, dp(8), 0, 0);
            col.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));
            col.addView(step, new LinearLayout.LayoutParams(MATCH, WRAP));
            showPage(wrapScroll(col));

            final File dir = projectDir;
            new Thread(new Runnable() {
                public void run() {
                    try {
                        String text = projectSource(dir);
                        long t0 = System.currentTimeMillis();
                        final File apk = pack(dir, text);
                        final long ms = System.currentTimeMillis() - t0;
                        runOnUiThread(new Runnable() {
                            public void run() {
                                openPage(resultPage(dir, apk, ms));
                            }
                        });
                    } catch (final Throwable t) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                openPage(failPage(dir, t));
                            }
                        });
                    }
                }
            }).start();
        };
    }

    private Runnable resultPage(final File dir, File apk, long ms) {
        return () -> {
            setHeader("编译结果", true, "再编一次", v -> openPage(compilePage(dir)));
            Engine.Result r = Engine.parse(projectSource(dir));

            LinearLayout col = pageColumn();
            col.addView(label("安装包已生成", 16, C_ACCENT_D, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));
            col.addView(outRow("1", "界面段", r.segs.size() + " 个", true));
            col.addView(outRow("2", "包名", "com.duiyu." + pkgName(dir.getName()), true));
            col.addView(outRow("3", "体积", Math.max(1, apk.length() / 1024) + " KB", true));
            col.addView(outRow("4", "用时", ms + " 毫秒", true));

            TextView path = label(apk.getAbsolutePath(), 11, C_TXT2, false);
            path.setPadding(dp(2), dp(12), dp(2), 0);
            col.addView(path, new LinearLayout.LayoutParams(MATCH, WRAP));

            LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setPadding(0, dp(8), 0, dp(8));

            final File apkFile = apk;
            TextView install = primaryBtn("安装", v -> installApk(apkFile));
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(46), 1);
            lp1.rightMargin = dp(8);
            bar.addView(install, lp1);

            bar.addView(plainBtn("返回编辑器", v -> goBack()),
                    new LinearLayout.LayoutParams(0, dp(46), 1));

            showPageWithBottom(wrapScroll(col), bar);
        };
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable e) {
            return "?";
        }
    }

    private Runnable failPage(final File dir, Throwable t) {
        return () -> {
            setHeader("编译失败", true, "再试一次", v -> openPage(compilePage(dir)));
            LinearLayout col = pageColumn();
            col.addView(label("没编出来 · 版本 " + version(), 15, C_RED, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));
            TextView msg = label(String.valueOf(t), 12, C_RED, false);
            msg.setTextIsSelectable(true);
            msg.setPadding(dp(2), dp(8), dp(2), 0);
            col.addView(msg, new LinearLayout.LayoutParams(MATCH, WRAP));
            showPageWithBottom(wrapScroll(col), primaryBtn("返回编辑器", v -> goBack()));
        };
    }

    private File pack(File projectDir, String source) throws Exception {
        boolean hasJava = source.indexOf("[[java:") >= 0;
        if (!hasJava) {
            return packFast(projectDir, source, readAsset("runtime.dex"));
        }
        prepareTools();

        String[] pcf = projectConf(projectDir);
        String name = pcf[0];
        String pkg = "com.duiyu." + pcf[1];

        File work = new File(getFilesDir(), "work/" + pkgName(name));
        deleteTree(work);
        File srcDir = new File(work, "src/com/duiyu/app");
        srcDir.mkdirs();
        File engDir = new File(work, "src/com/feinanshu/duiyucompiler");
        engDir.mkdirs();
        File outDir = new File(work, "classes");
        outDir.mkdirs();

        String globals = "";
        java.util.ArrayList<String> perms = new java.util.ArrayList<>();
        int ra = source.indexOf("[[root]]");
        if (ra >= 0) {
            int rb = source.indexOf("[[/root]]", ra);
            if (rb < 0) {
                throw new IllegalStateException("[[root]] 没有结尾 [[/root]]");
            }
            String block = source.substring(ra + 8, rb);
            StringBuilder gl = new StringBuilder();
            for (String line : block.split("\n")) {
                String t = line.trim();
                if (t.startsWith("android.permission.") || t.startsWith("permission ")) {
                    String pm = t.startsWith("permission ") ? t.substring(11).trim() : t;
                    if (pm.length() > 0) {
                        perms.add(pm);
                    }
                    continue;
                }
                gl.append(line).append('\n');
            }
            globals = gl.toString();
            source = source.substring(0, ra) + source.substring(rb + 9);
        }

        String natives = "";
        String dispatch = "";
        String jsDispatch = "";
        String webApi = "";
        int i = 0;
        while (true) {
            int a = source.indexOf("[[java:", i);
            if (a < 0) {
                break;
            }
            int headEnd = source.indexOf("]]", a);
            if (headEnd < 0) {
                break;
            }
            String head = source.substring(a + 7, headEnd).trim();
            int b = source.indexOf("[[/java]]", headEnd);
            if (b < 0) {
                throw new IllegalStateException("[[java:" + head + "]] 没有结尾 [[/java]]");
            }
            String body = source.substring(headEnd + 2, b);
            String method = head;
            String[] params = new String[0];
            int colon = head.indexOf(':');
            if (colon > 0) {
                method = head.substring(0, colon).trim();
                String rest = head.substring(colon + 1).trim();
                if (rest.length() > 0) {
                    params = rest.split(",");
                }
            }
            boolean gives = body.matches("(?s).*\\breturn\\b.*");
            StringBuilder decl = new StringBuilder();
            StringBuilder call = new StringBuilder();
            for (int k = 0; k < params.length; k++) {
                String pn = params[k].trim();
                if (decl.length() > 0) {
                    decl.append(", ");
                    call.append(", ");
                }
                decl.append("String ").append(pn);
                call.append("__arg(args,").append(k).append(")");
            }
            String sig = (gives ? "public String " : "public void ") + method + "(" + decl + ")";
            natives = natives + "\n    " + sig + " {\n" + body + "\n    }\n";
            if (params.length == 0) {
                dispatch = dispatch + "            if (n.equals(\"" + method + "\")) {\n                " + (gives ? "toast(" + method + "());" : method + "();") + "\n                return;\n            }\n";
                jsDispatch = jsDispatch + "        if (name.equals(\"" + method + "\")) {\n            " + (gives ? "return " + method + "();" : method + "();\n            return \"\";") + "\n        }\n";
            } else {
                dispatch = dispatch + "            if (n.equals(\"" + method + "\")) {\n                " + (gives ? "toast(" + method + "(" + call + "))" : method + "(" + call + ")") + ";\n                return;\n            }\n";
                jsDispatch = jsDispatch + "        if (name.equals(\"" + method + "\")) {\n            " + (gives ? "return " + method + "(" + call + ");" : method + "(" + call + ");\n            return \"\";") + "\n        }\n";
            }
            StringBuilder wArgs = new StringBuilder();
            StringBuilder wDecl = new StringBuilder();
            for (int k = 0; k < params.length; k++) {
                if (k > 0) {
                    wArgs.append(", ");
                    wDecl.append(", ");
                }
                wArgs.append("a").append(k);
                wDecl.append("String a").append(k);
            }
            webApi = webApi + "        @android.webkit.JavascriptInterface\n        public String " + method + "(" + wDecl + ") {\n            return __webCall(\"" + method + "\", new String[] { " + wArgs + " });\n        }\n\n";
            i = b + 9;
        }

        String tmpl = new String(readAsset("main.tmpl"), "UTF-8");
        tmpl = tmpl.replace("{{NATIVES}}", natives).replace("{{DISPATCH}}", dispatch).replace("{{JSDISPATCH}}", jsDispatch).replace("{{WEBAPI}}", webApi).replace("{{GLOBALS}}", globals);
        writeFile(new File(srcDir, "Main.java"), tmpl.getBytes("UTF-8"));
        writeFile(new File(engDir, "Engine.java"), readAsset("engine.src"));

        List<File> extraJava = new ArrayList<File>();
        java.util.regex.Matcher jm = java.util.regex.Pattern
                .compile("\\[\\[file:([A-Za-z0-9_]+):java\\]\\]").matcher(source);
        while (jm.find()) {
            String cls = jm.group(1);
            int hb = source.indexOf("]]", jm.start());
            int fe = source.indexOf("[[/file]]", hb);
            if (fe < 0) {
                throw new IllegalStateException("[[file:" + cls + ":java]] 没有结尾 [[/file]]");
            }
            File jf = new File(srcDir, cls + ".java");
            StringBuilder jc = new StringBuilder("package com.duiyu.app;\n");
            for (String jl : source.substring(hb + 2, fe).split("\n")) {
                if (!jl.trim().startsWith("package ")) {
                    jc.append(jl).append('\n');
                }
            }
            writeFile(jf, jc.toString().getBytes("UTF-8"));
            extraJava.add(jf);
        }

        File androidJar = new File(getFilesDir(), "tools/android.jar");
        Toolkit tk = new Toolkit(new File(getFilesDir(), "tools"), getCacheDir());

        List<File> cp = new ArrayList<File>();
        cp.add(androidJar);
        cp.add(new File(getFilesDir(), "tools/rhino.jar"));
        List<File> sources = new ArrayList<File>();
        sources.add(new File(srcDir, "Main.java"));
        sources.add(new File(engDir, "Engine.java"));
        sources.addAll(extraJava);

        if (!tk.javac(outDir, cp, sources)) {
            throw new IllegalStateException(diagnose() + " " + tk.probe() + "\n" + tk.lastLog);
        }

        List<File> classes = new ArrayList<File>();
        collect(outDir, classes);

        File dexDir = new File(work, "dex");
        dexDir.mkdirs();
        if (!tk.dex(dexDir, androidJar, classes, 24)) {
            throw new IllegalStateException(tk.lastLog);
        }

        byte[] dex = readFile(new File(dexDir, "classes.dex"));

        Ax ax = new Ax();
        ax.tag(null, "manifest").attrString(null, "package", pkg)
                .attrInt(Ax.ANDROID, "versionCode", parseInt(pcf[3], 1))
                .attrString(Ax.ANDROID, "versionName", pcf[2]);
        ax.tag(null, "uses-sdk").attrInt(Ax.ANDROID, "minSdkVersion", 24).attrInt(Ax.ANDROID, "targetSdkVersion", 28).end();
        ax.tag(null, "uses-permission").attrString(Ax.ANDROID, "name", "android.permission.INTERNET").end();
        ax.tag(null, "uses-permission").attrString(Ax.ANDROID, "name", "android.permission.ACCESS_NETWORK_STATE").end();
        for (String pm : perms) {
            ax.tag(null, "uses-permission").attrString(Ax.ANDROID, "name", pm).end();
        }
        ax.tag(null, "application").attrString(Ax.ANDROID, "label", name)
                .attrRef(Ax.ANDROID, "icon", 0x7f010000)
                .attrBool(Ax.ANDROID, "usesCleartextTraffic", true);
        ax.tag(null, "activity").attrString(Ax.ANDROID, "name", "com.duiyu.app.Main")
                .attrBool(Ax.ANDROID, "exported", true)
                .attrInt(Ax.ANDROID, "screenOrientation", 1);
        ax.tag(null, "intent-filter");
        ax.tag(null, "action").attrString(Ax.ANDROID, "name", "android.intent.action.MAIN").end();
        ax.tag(null, "category").attrString(Ax.ANDROID, "name", "android.intent.category.LAUNCHER").end();
        ax.end().end().end().end();

        Apk apk = new Apk();
        apk.put("AndroidManifest.xml", ax.build());
        apk.put("classes.dex", dex);
        if (source.indexOf("<script") >= 0) {
            apk.put("classes2.dex", readAsset("rhino.dex"));
        }
        apk.put("assets/app.duiyu", source.getBytes("UTF-8"));
        putIcon(apk, projectDir);

        KeyFactory kf = KeyFactory.getInstance("RSA");
        PrivateKey key = kf.generatePrivate(new PKCS8EncodedKeySpec(readAsset("duiyu.key")));
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        X509Certificate cert = (X509Certificate) cf.generateCertificate(
                new ByteArrayInputStream(readAsset("duiyu.crt")));

        byte[] bytes = apk.build(key, cert);

        File outBuild = new File(projectDir, "build");
        if (!outBuild.exists()) {
            outBuild.mkdirs();
        }
        File out = new File(outBuild, name + ".apk");
        writeFile(out, bytes);
        return out;
    }

    private File packFast(File projectDir, String source, byte[] dex) throws Exception {
        String[] pcf = projectConf(projectDir);
        String name = pcf[0];
        String pkg = "com.duiyu." + pcf[1];

        Ax ax = new Ax();
        ax.tag(null, "manifest").attrString(null, "package", pkg)
                .attrInt(Ax.ANDROID, "versionCode", parseInt(pcf[3], 1))
                .attrString(Ax.ANDROID, "versionName", pcf[2]);
        ax.tag(null, "uses-sdk").attrInt(Ax.ANDROID, "minSdkVersion", 24).attrInt(Ax.ANDROID, "targetSdkVersion", 28).end();
        ax.tag(null, "application").attrString(Ax.ANDROID, "label", name)
                .attrRef(Ax.ANDROID, "icon", 0x7f010000);
        ax.tag(null, "activity").attrString(Ax.ANDROID, "name", "com.duiyu.app.Main")
                .attrBool(Ax.ANDROID, "exported", true)
                .attrInt(Ax.ANDROID, "screenOrientation", 1);
        ax.tag(null, "intent-filter");
        ax.tag(null, "action").attrString(Ax.ANDROID, "name", "android.intent.action.MAIN").end();
        ax.tag(null, "category").attrString(Ax.ANDROID, "name", "android.intent.category.LAUNCHER").end();
        ax.end().end().end().end();

        Apk apk = new Apk();
        apk.put("AndroidManifest.xml", ax.build());
        apk.put("classes.dex", dex);
        if (source.indexOf("<script") >= 0) {
            apk.put("classes2.dex", readAsset("rhino.dex"));
        }
        apk.put("assets/app.duiyu", source.getBytes("UTF-8"));
        putIcon(apk, projectDir);

        KeyFactory kf = KeyFactory.getInstance("RSA");
        PrivateKey key = kf.generatePrivate(new PKCS8EncodedKeySpec(readAsset("duiyu.key")));
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        X509Certificate cert = (X509Certificate) cf.generateCertificate(
                new ByteArrayInputStream(readAsset("duiyu.crt")));

        byte[] bytes = apk.build(key, cert);

        File outBuild = new File(projectDir, "build");
        if (!outBuild.exists()) {
            outBuild.mkdirs();
        }
        File out = new File(outBuild, name + ".apk");
        writeFile(out, bytes);
        return out;
    }

    private String diagnose() {
        StringBuilder sb = new StringBuilder();
        File dir = new File(getFilesDir(), "tools");
        File aj = new File(dir, "android.jar");
        File ecj = new File(dir, "ecj.zip");
        sb.append("android.jar=").append(aj.length());
        sb.append(" ecj.zip=").append(ecj.length());
        try {
            java.util.zip.ZipFile z = new java.util.zip.ZipFile(aj);
            java.util.zip.ZipEntry e = z.getEntry("java/lang/Object.class");
            if (e == null) {
                sb.append(" Object.class=缺失");
            } else {
                InputStream in = z.getInputStream(e);
                byte[] head = new byte[8];
                int n = in.read(head);
                in.close();
                sb.append(" Object.class=").append(n).append("字节,头=");
                for (int i = 0; i < n; i++) {
                    sb.append(String.format("%02x", Integer.valueOf(head[i] & 0xff)));
                }
            }
            z.close();
        } catch (Throwable t) {
            sb.append(" 读jar失败:").append(t);
        }
        return sb.toString();
    }

    private String[] projectConf(File dir) {
        String name = dir.getName();
        String pkg = pkgName(name);
        String ver = "1.0";
        String code = "1";
        String icon = "";
        String orient = "portrait";
        File f = new File(dir, "duiyu.conf");
        if (f.exists()) {
            for (String line : readText(f).split("\n")) {
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String k = line.substring(0, eq).trim();
                String v = line.substring(eq + 1).trim();
                if (k.equals("name") && v.length() > 0) {
                    name = v;
                } else if (k.equals("pkg") && v.length() > 0) {
                    pkg = pkgName(v);
                } else if (k.equals("ver") && v.length() > 0) {
                    ver = v;
                } else if (k.equals("code") && v.length() > 0) {
                    code = v;
                } else if (k.equals("icon")) {
                    icon = v;
                } else if (k.equals("orient") && v.length() > 0) {
                    orient = v;
                }
            }
        }
        return new String[]{name, pkg, ver, code, icon, orient};
    }

    private void putIcon(Apk apk, File dir) throws Exception {
        String[] cf = projectConf(dir);
        apk.put("resources.arsc", readAsset("appres/resources.arsc"));
        byte[] png = null;
        if (cf[4].length() > 0) {
            File f = new File(cf[4]);
            if (!f.isAbsolute()) {
                f = new File(dir, cf[4]);
            }
            if (f.exists()) {
                png = readFile(f);
            }
        }
        if (png == null) {
            png = readAsset("appres/ic_launcher.png");
        }
        apk.put("res/mipmap/ic_launcher.png", png);
    }

    private int parseInt(String v, int def) {
        try {
            return Integer.parseInt(v.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private String pkgName(String raw) {
        StringBuilder sb = new StringBuilder();
        String low = raw.toLowerCase();
        for (int i = 0; i < low.length(); i++) {
            char c = low.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        if (sb.length() == 0) {
            sb.append("app");
        }
        if (sb.charAt(0) >= '0' && sb.charAt(0) <= '9') {
            sb.insert(0, 'p');
        }
        return sb.toString();
    }

    private byte[] readAsset(String name) throws Exception {
        InputStream in = getAssets().open(name);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) {
            o.write(buf, 0, n);
        }
        in.close();
        return o.toByteArray();
    }

    private static final String TOOL_VER = "0.9.7";

    private void prepareTools() throws Exception {
        File dir = new File(getFilesDir(), "tools");
        File mark = new File(dir, "ready");
        if (mark.exists()) {
            String v = "";
            try {
                v = new String(readFile(mark), "UTF-8").trim();
            } catch (Exception e) {
                v = "";
            }
            if (TOOL_VER.equals(v)) {
                return;
            }
        }
        dir.mkdirs();
        copyAsset("ecj.zip", new File(dir, "ecj.zip"));
        copyAsset("d8.zip", new File(dir, "d8.zip"));
        copyAsset("ecjres.zip", new File(dir, "ecjres.zip"));
        unzip(new File(dir, "ecjres.zip"), new File(dir, "ecjres"));
        copyAsset("android.jar", new File(dir, "android.jar"));
        copyAsset("rhino.jar", new File(dir, "rhino.jar"));
        writeFile(mark, TOOL_VER.getBytes("UTF-8"));
    }

    private void unzip(File zip, File dir) throws Exception {
        java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(new java.io.FileInputStream(zip));
        java.util.zip.ZipEntry e;
        byte[] buf = new byte[16384];
        while ((e = zin.getNextEntry()) != null) {
            File f = new File(dir, e.getName());
            if (e.isDirectory()) {
                f.mkdirs();
                continue;
            }
            f.getParentFile().mkdirs();
            FileOutputStream fo = new FileOutputStream(f);
            int n;
            while ((n = zin.read(buf)) > 0) {
                fo.write(buf, 0, n);
            }
            fo.close();
        }
        zin.close();
    }

    private void copy(String s) {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(android.content.ClipData.newPlainText("duiyu", s == null ? "" : s));
        }
    }

    private void copyAsset(String name, File out) throws Exception {
        InputStream in = getAssets().open(name);
        FileOutputStream fo = new FileOutputStream(out);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) {
            fo.write(buf, 0, n);
        }
        fo.close();
        in.close();
    }

    private void collect(File dir, List<File> out) {
        File[] fs = dir.listFiles();
        if (fs == null) {
            return;
        }
        for (File f : fs) {
            if (f.isDirectory()) {
                collect(f, out);
            } else if (f.getName().endsWith(".class")) {
                out.add(f);
            }
        }
    }


    private byte[] readFile(File f) throws Exception {
        byte[] b = new byte[(int) f.length()];
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        int off = 0;
        while (off < b.length) {
            int n = in.read(b, off, b.length - off);
            if (n < 0) {
                break;
            }
            off += n;
        }
        in.close();
        return b;
    }

    private void writeFile(File f, byte[] data) throws Exception {
        FileOutputStream fo = new FileOutputStream(f);
        fo.write(data);
        fo.close();
    }

    private void installApk(File f) {
        try {
            Uri uri = Uri.parse("content://" + ApkProvider.AUTH + f.getAbsolutePath());
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            grantUriPermission("com.android.packageinstaller", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Throwable e) {
            toast("打不开安装器，去文件管理器点这个 APK：" + f.getName());
        }
    }

    private Runnable previewPage(final File projectDir, final String start) {
        return () -> {
            currentProject = projectDir;
            setHeader("预览", true, "编译", v -> openPage(compilePage(projectDir)));
            FrameLayout host = new FrameLayout(this);
            host.setBackgroundColor(C_BG);
            previewHost = host;
            showPage(host);
            renderPreview(findSeg(start));
        };
    }

    private Engine.Seg findSeg(String name) {
        if (segs == null || segs.isEmpty()) {
            return null;
        }
        if (name != null) {
            for (Engine.Seg s : segs) {
                if (s.name.equals(name)) {
                    return s;
                }
            }
        }
        return segs.get(0);
    }

    private void renderPreview(Engine.Seg s) {
        if (s == null || previewHost == null) {
            toast("没有可以显示的界面段");
            return;
        }
        ids = new HashMap<>();
        js = new Engine.Js(this, ids);
        js.load(s.script);

        View v = Engine.render(this, s, ids, p -> gotoPage(p));
        ScrollView sv = pageScroll();
        sv.addView(v, new FrameLayout.LayoutParams(MATCH, WRAP));

        previewHost.removeAllViews();
        previewHost.addView(sv, new FrameLayout.LayoutParams(MATCH, MATCH));

        titleView.setText("预览 · " + s.name);
        js.fire("onLoad");
    }

    private void gotoPage(String name) {
        Engine.Seg s = findSeg(name);
        if (s == null) {
            toast("没有这个界面段：" + name);
            return;
        }
        if (!s.name.equals(name)) {
            toast("没有这个界面段：" + name + "，显示的是第一个");
        }
        renderPreview(s);
    }

    private LinearLayout outRow(String no, String title, String detail, boolean ok) {
        LinearLayout row = card();
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);

        TextView n = label(no, 11, C_TXT2, false);
        line.addView(n, new LinearLayout.LayoutParams(dp(20), WRAP));

        TextView t = label(title, 13, C_TXT, false);
        line.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));

        TextView d = label(detail, 11, ok ? C_TXT2 : C_RED, false);
        line.addView(d, new LinearLayout.LayoutParams(WRAP, WRAP));

        TextView mark = label(ok ? "✓" : "×", 14, ok ? C_ACCENT_D : C_RED, true);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(22), WRAP);
        mp.leftMargin = dp(6);
        line.addView(mark, mp);

        row.addView(line, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        row.setLayoutParams(lp);
        return row;
    }

    private JSONArray channels() {
        try {
            return new JSONArray(prefs.getString("ai_channels", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void putChannels(JSONArray a) {
        prefs.edit().putString("ai_channels", a.toString()).apply();
    }

    private JSONObject channel(int i) {
        JSONArray a = channels();
        return a.optJSONObject(i);
    }

    private static final String AI_SYS = "你是代码修改助手。文件使用堆域语法："
            + "[[file:名]] 与 [[/file]] 之间是 HTML 风格标签，可用 body/div/h1-h6/p/ul/li/blockquote/table/tr/td/th/code/span/strong/em/a/br，"
            + "并可在其中写 <style> 与 <script>；[[web:名]] 与 [[/web]] 之间是完整 HTML 网页；"
            + "[[java:名:参数]] 与 [[/java]] 之间是 Java 方法体，写 return 就是返回字符串。\n"
            + "[[file:类名:java]] 与 [[/file]] 之间直接写 Java 类，自动补 package com.duiyu.app，可被 [[java:]] 直接调用。"
            + "只输出修改后的完整文件内容，不要解释，不要代码围栏，不要省略号。";

    private void aiAssist(final CodeEditor ed, final File src) {
        final JSONArray a = channels();
        if (a.length() == 0) {
            toast("先去 AI 连接器加一条通道");
            openPage(connectorPage());
            return;
        }
        if (a.length() == 1) {
            askAi(a.optJSONObject(0), ed);
            return;
        }
        String[] names = new String[a.length()];
        for (int i = 0; i < a.length(); i++) {
            JSONObject c = a.optJSONObject(i);
            names[i] = c == null ? "通道" + (i + 1) : c.optString("name", "通道" + (i + 1));
        }
        new AlertDialog.Builder(this)
                .setTitle("用哪条通道")
                .setItems(names, (d, w) -> askAi(a.optJSONObject(w), ed))
                .show();
    }

    private void askAi(final JSONObject ch, final CodeEditor ed) {
        if (ch == null) {
            toast("这条通道读不出来");
            return;
        }
        final EditText et = new EditText(this);
        et.setHint("要它做什么，例如：把配色换成深色，结构不要动");
        et.setMinLines(3);
        et.setGravity(Gravity.TOP | Gravity.START);
        new AlertDialog.Builder(this)
                .setTitle("AI · " + ch.optString("name", "通道"))
                .setView(et)
                .setNegativeButton("取消", null)
                .setPositiveButton("发送", (d, w) -> {
                    String ask = et.getText().toString().trim();
                    if (ask.length() == 0) {
                        return;
                    }
                    final String code = ed.getText().toString();
                    toast("已发送，等回复…");
                    new Thread(() -> {
                        String out = "";
                        String err = null;
                        try {
                            out = aiCall(ch, AI_SYS, "要求：" + ask + "\n\n当前文件：\n" + code);
                        } catch (Exception e) {
                            err = e.getMessage();
                        }
                        final String res = out;
                        final String e2 = err;
                        runOnUiThread(() -> {
                            if (e2 != null) {
                                toast("失败：" + e2);
                            } else {
                                showAiResult(ed, stripFence(res));
                            }
                        });
                    }).start();
                })
                .show();
    }

    private String stripFence(String t) {
        String s = t == null ? "" : t.trim();
        if (s.startsWith("```")) {
            int nl = s.indexOf('\n');
            if (nl > 0) {
                s = s.substring(nl + 1);
            }
            if (s.endsWith("```")) {
                s = s.substring(0, s.length() - 3);
            }
        }
        return s.trim();
    }

    private void showAiResult(final CodeEditor ed, final String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setPadding(dp(12), dp(10), dp(12), dp(10));
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle("AI 返回")
                .setView(sv)
                .setNegativeButton("不要", null)
                .setNeutralButton("插到末尾", (d, w) -> {
                    ed.getText().append("\n" + text + "\n");
                    Highlighter.apply(ed.getText());
                })
                .setPositiveButton("替换全文", (d, w) -> {
                    ed.setText(text);
                    Highlighter.apply(ed.getText());
                })
                .show();
    }

    private Runnable connectorPage() {
        return () -> {
            setHeader("AI 连接器", true, "新增", v -> editChannel(-1, this::reloadConnector));

            LinearLayout col = pageColumn();
            col.addView(label("通道", 15, C_TXT, true), new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(label("这里只放一个通用的 HTTP 钩子：地址、密钥、模型、请求模板、取值路径都由你填。",
                    11, C_TXT2, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            col.addView(hline(), new LinearLayout.LayoutParams(MATCH, dp(2)));

            JSONArray a = channels();
            if (a.length() == 0) {
                col.addView(label("还没有通道，右上角新增一条。", 12, C_TXT2, false),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            for (int i = 0; i < a.length(); i++) {
                JSONObject c = a.optJSONObject(i);
                if (c == null) {
                    continue;
                }
                final int idx = i;
                LinearLayout row = card();
                row.addView(label(c.optString("name", "未命名"), 14, C_TXT, true),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
                row.addView(label(c.optString("url", "") + " · " + c.optString("model", ""), 11, C_TXT2, false),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
                row.setOnClickListener(v -> editChannel(idx, this::reloadConnector));
                row.setOnLongClickListener(v -> {
                    confirmDelete("通道 " + c.optString("name", ""), () -> {
                        JSONArray b = channels();
                        JSONArray out = new JSONArray();
                        for (int k = 0; k < b.length(); k++) {
                            if (k != idx) {
                                out.put(b.opt(k));
                            }
                        }
                        putChannels(out);
                        reloadConnector();
                    });
                    return true;
                });
                col.addView(row);
            }

            TextView tip = label("调用走平板自己的网络，密钥存在本机 SharedPreferences 里。", 11, C_TXT2, false);
            tip.setPadding(dp(2), dp(12), dp(2), 0);
            col.addView(tip, new LinearLayout.LayoutParams(MATCH, WRAP));

            LinearLayout im = card();
            im.addView(label("⇩ 粘贴导入通道", 14, C_TXT, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            im.addView(label("把一段 JSON 贴进来，自动生成通道", 11, C_TXT2, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            im.setOnClickListener(v -> importChannels());
            col.addView(im);

            LinearLayout ex = card();
            ex.addView(label("⇧ 导出通道到剪贴板", 14, C_TXT, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            ex.addView(label("复制出去备份或换机", 11, C_TXT2, false), new LinearLayout.LayoutParams(MATCH, WRAP));
            ex.setOnClickListener(v -> {
                copy(channels().toString());
                toast("已复制 " + channels().length() + " 条通道");
            });
            col.addView(ex);

            showPageWithBottom(wrapScroll(col), primaryBtn("新增通道", v -> editChannel(-1, this::reloadConnector)));
        };
    }

    private void importChannels() {
        final EditText et = new EditText(this);
        et.setHint("[{\"name\":\"…\",\"url\":\"…\",\"key\":\"…\",\"model\":\"…\"}]");
        et.setMinLines(5);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setTextSize(12);
        new AlertDialog.Builder(this)
                .setTitle("粘贴通道 JSON")
                .setView(et)
                .setNegativeButton("取消", null)
                .setPositiveButton("导入", (d, w) -> {
                    String t = et.getText().toString().trim();
                    try {
                        JSONArray add = new JSONArray();
                        if (t.startsWith("[")) {
                            add = new JSONArray(t);
                        } else if (t.startsWith("{")) {
                            add.put(new JSONObject(t));
                        } else {
                            toast("看着不像 JSON");
                            return;
                        }
                        JSONArray cur = channels();
                        for (int i = 0; i < add.length(); i++) {
                            JSONObject c = add.optJSONObject(i);
                            if (c == null) {
                                continue;
                            }
                            if (c.optString("path").length() == 0) {
                                c.put("path", "choices.0.message.content");
                            }
                            cur.put(c);
                        }
                        putChannels(cur);
                        toast("已导入 " + add.length() + " 条");
                        reloadConnector();
                    } catch (Exception e) {
                        toast("JSON 不对：" + e.getMessage());
                    }
                })
                .show();
    }

    private void reloadConnector() {
        reload(connectorPage());
    }

    private void editChannel(final int index, final Runnable after) {
        final JSONObject c = index >= 0 ? channel(index) : new JSONObject();
        final EditText fName = field("名称，如 DeepSeek", c.optString("name", ""));
        final EditText fUrl = field("接口地址", c.optString("url", ""));
        final EditText fKey = field("密钥", c.optString("key", ""));
        final EditText fModel = field("模型", c.optString("model", ""));
        final EditText fPath = field("取值路径", c.optString("path", "choices.0.message.content"));
        final EditText fTpl = field("请求模板，可留空", c.optString("tpl", ""));
        fTpl.setMinLines(3);
        fTpl.setGravity(Gravity.TOP | Gravity.START);
        fPath.setTextSize(12);
        fTpl.setTextSize(12);

        LinearLayout col = pageColumn();
        col.addView(fName, lpField());
        col.addView(fUrl, lpField());
        col.addView(fKey, lpField());
        col.addView(fModel, lpField());
        col.addView(fPath, lpField());

        TextView ph = label("留空就用 OpenAI 兼容格式：messages 里放 system 与 user。要自定义就写模板，"
                + "占位符 {{sys}} {{prompt}} {{model}} 会被替换。", 11, C_TXT2, false);
        ph.setPadding(dp(2), dp(10), dp(2), dp(4));
        col.addView(ph, new LinearLayout.LayoutParams(MATCH, WRAP));
        col.addView(fTpl, lpField());

        TextView test = plainBtn("测试这条", v -> testChannel(fName.getText().toString(), fUrl.getText().toString(),
                fKey.getText().toString(), fModel.getText().toString(), fPath.getText().toString(),
                fTpl.getText().toString()));
        col.addView(test, lpBtn());

        showPageWithBottom(wrapScroll(col), primaryBtn("保存通道", v -> {
            try {
                JSONObject n = new JSONObject();
                n.put("name", fName.getText().toString().trim());
                n.put("url", fUrl.getText().toString().trim());
                n.put("key", fKey.getText().toString().trim());
                n.put("model", fModel.getText().toString().trim());
                n.put("path", fPath.getText().toString().trim());
                n.put("tpl", fTpl.getText().toString());
                JSONArray a = channels();
                JSONArray out = new JSONArray();
                for (int k = 0; k < a.length(); k++) {
                    if (index < 0 || k != index) {
                        out.put(a.opt(k));
                    } else {
                        out.put(n);
                    }
                }
                if (index < 0) {
                    out.put(n);
                }
                putChannels(out);
                toast("已保存");
                after.run();
            } catch (Exception e) {
                toast("保存失败：" + e.getMessage());
            }
        }));
    }

    private String esc(String s) {
        String q = JSONObject.quote(s == null ? "" : s);
        return q.substring(1, q.length() - 1);
    }

    private String pick(String json, String path) {
        try {
            Object cur = new JSONObject(json);
            for (String seg : path.split("\\.")) {
                if (cur == null) {
                    return "";
                }
                if (seg.matches("\\d+")) {
                    JSONArray arr = (JSONArray) cur;
                    cur = arr.opt(Integer.parseInt(seg));
                } else {
                    JSONObject o = (JSONObject) cur;
                    cur = o.opt(seg);
                }
            }
            return cur == null ? "" : String.valueOf(cur);
        } catch (Exception e) {
            return json;
        }
    }

    private String aiCall(JSONObject c, String system, String prompt) throws Exception {
        String url = c.optString("url").trim();
        if (url.length() == 0) {
            throw new IllegalStateException("还没有填接口地址");
        }
        String key = c.optString("key").trim();
        String model = c.optString("model").trim();
        String tpl = c.optString("tpl", "");
        String body;
        if (tpl == null || tpl.trim().length() == 0) {
            body = "{\"model\":" + JSONObject.quote(model)
                    + ",\"temperature\":0.2,\"messages\":[{\"role\":\"system\",\"content\":"
                    + JSONObject.quote(system) + "},{\"role\":\"user\",\"content\":"
                    + JSONObject.quote(prompt) + "}]}";
        } else {
            body = tpl.replace("{{model}}", esc(model)).replace("{{sys}}", esc(system)).replace("{{prompt}}", esc(prompt));
        }
        java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(60000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        if (key.length() > 0) {
            conn.setRequestProperty("Authorization", "Bearer " + key);
        }
        conn.getOutputStream().write(body.getBytes("UTF-8"));
        int code = conn.getResponseCode();
        java.io.InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (is != null) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) {
                sb.append(new String(buf, 0, n, "UTF-8"));
            }
            is.close();
        }
        if (code >= 400) {
            throw new IllegalStateException("HTTP " + code + " · " + sb);
        }
        return pick(sb.toString(), c.optString("path", "choices.0.message.content"));
    }

    private void testChannel(final String name, final String url, final String key, final String model,
                             final String path, final String tpl) {
        try {
            JSONObject c = new JSONObject();
            c.put("name", name);
            c.put("url", url);
            c.put("key", key);
            c.put("model", model);
            c.put("path", path);
            c.put("tpl", tpl);
            toast("正在连接…");
            new Thread(() -> {
                String show;
                try {
                    show = "通了：" + aiCall(c, "你是测试助手。", "回一个字：好");
                } catch (Exception e) {
                    show = "失败：" + e.getMessage();
                }
                final String f = show;
                runOnUiThread(() -> toast(f.length() > 180 ? f.substring(0, 180) : f));
            }).start();
        } catch (Exception e) {
            toast("参数不对：" + e.getMessage());
        }
    }

    private EditText field(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setTextSize(13);
        et.setSingleLine(true);
        et.setBackgroundDrawable(bg(C_CARD, 2, 2, C_LINE));
        et.setPadding(dp(10), dp(8), dp(10), dp(8));
        return et;
    }

    private LinearLayout.LayoutParams lpField() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(6);
        return lp;
    }

    private LinearLayout.LayoutParams lpBtn() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, dp(40));
        lp.topMargin = dp(6);
        return lp;
    }

    private void testConnector(final String url, final String key, final String model) {
        if (url == null || url.trim().length() == 0) {
            toast("先填接口地址");
            return;
        }
        if (key == null || key.trim().length() == 0) {
            toast("先填 API Key");
            return;
        }
        toast("正在连接…");
        final String u = url.trim();
        final String k = key.trim();
        final String m = model == null || model.trim().length() == 0 ? "deepseek-chat" : model.trim();
        new Thread(() -> {
            String result;
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.setRequestProperty("Authorization", "Bearer " + k);
                String body = "{\"model\":\"" + m + "\",\"messages\":[{\"role\":\"user\",\"content\":\"ping\"}],\"max_tokens\":8}";
                c.getOutputStream().write(body.getBytes("UTF-8"));
                int code = c.getResponseCode();
                java.io.InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
                StringBuilder sb = new StringBuilder();
                if (is != null) {
                    byte[] buf = new byte[2048];
                    int n;
                    while ((n = is.read(buf)) > 0) {
                        sb.append(new String(buf, 0, n, "UTF-8"));
                    }
                    is.close();
                }
                result = code + " · " + (sb.length() > 160 ? sb.substring(0, 160) : sb.toString());
            } catch (Exception e) {
                result = "失败：" + e.getMessage();
            }
            final String show = result;
            runOnUiThread(() -> toast(show));
        }).start();
    }

    private void newProject(final File parent) {
        EditText et = new EditText(this);
        et.setHint("项目名称");
        et.setTextSize(15);
        new AlertDialog.Builder(this)
                .setTitle("新建项目")
                .setView(et)
                .setNegativeButton("取消", null)
                .setPositiveButton("创建", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.length() == 0) {
                        toast("名称不能为空");
                        return;
                    }
                    File dir = new File(parent, name);
                    if (!dir.exists() && !dir.mkdirs()) {
                        toast("创建失败，检查权限");
                        return;
                    }
                    File src = new File(dir, "source.duiyu");
                    if (!src.exists()) {
                        writeText(src, "[[file:home]]\n<text>你好</text>\n\n<style>\ntext { color:#122337; font-size:16px; }\n</style>\n[[/file]]\n");
                    }
                    openPage(projectPage(dir));
                })
                .show();
    }

    private String readText(File f) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Exception e) {
            return "";
        }
        return sb.toString();
    }

    private void writeText(File f, String s) {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8")) {
            w.write(s);
        } catch (Exception e) {
            toast("写入失败：" + e.getMessage());
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}