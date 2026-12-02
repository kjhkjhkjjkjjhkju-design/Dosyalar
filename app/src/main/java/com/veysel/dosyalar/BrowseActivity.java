package com.veysel.dosyalar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;

public class BrowseActivity extends Activity {
    static ArrayList<File> clip;
    static boolean clipMove;
    static final SparseArray<ArrayList<E>> CC = new SparseArray<>();
    static final String[] IC = {"📄", "📁", "🖼️", "🎬", "📕", "📦", "🎵", "📄"};

    // type: 0 diğer, 1 klasör, 2 resim, 3 video, 4 pdf, 5 apk, 6 ses, 7 belge
    static final class E {
        final File f; final String name; final boolean dir; final long size, mod; final int type; String sub;
        E(File f, boolean isFile) {
            this.f = f; name = f.getName();
            dir = !isFile && f.isDirectory();
            size = dir ? 0 : f.length(); mod = f.lastModified();
            type = dir ? 1 : U.kind(name);
        }
    }

    static void sort(ArrayList<E> l, final int mode) {
        Collections.sort(l, new Comparator<E>() {
            public int compare(E a, E b) {
                if (a.dir != b.dir) return a.dir ? -1 : 1;
                if (mode == 1) return Long.compare(b.mod, a.mod);
                if (mode == 2) return Long.compare(b.size, a.size);
                return a.name.compareToIgnoreCase(b.name);
            }
        });
    }

    File root, cur;
    int cat, sort, tok;
    boolean grid, thumbs, scanning;
    int viewer;
    ArrayList<E> items = new ArrayList<>();
    ListView ll; GridView gv; AbsListView lv;
    Ad la, ga;
    TextView path, empty, count, gbtn;
    View paste, newDir, bRen, bInfo;
    View[] nrm, sl;
    HashSet<File> sel = new HashSet<>();
    String ttl;
    android.graphics.drawable.Drawable.ConstantState csN, csS;
    SharedPreferences sp;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = U.sp(this);
        grid = sp.getBoolean("grid", false);
        thumbs = sp.getBoolean("thumb", false);
        cat = getIntent().getIntExtra("cat", 0);
        ttl = getIntent().getStringExtra("title");
        if (cat == 0) root = cur = new File(getIntent().getStringExtra("path"));
        sort = cat == 0 ? 0 : 1;

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(U.BG);
        int p = U.dp(this, 32);
        page.setPadding(p, U.dp(this, 20), p, U.dp(this, 12));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        path = new TextView(this);
        path.setTextColor(U.TXT); path.setTextSize(18);
        path.setSingleLine(true); path.setEllipsize(TextUtils.TruncateAt.START);
        path.setText(cat == 0 ? cur.getPath() : ttl);
        head.addView(path, new LinearLayout.LayoutParams(0, -2, 1f));
        paste = U.btn(this, "Yapıştır", v -> paste());
        newDir = U.btn(this, "Yeni klasör", v -> newFolder());
        gbtn = U.btn(this, "Izgara", v -> toggleGrid());
        View srt = U.btn(this, "Sırala", v -> sortDialog());
        nrm = new View[]{paste, newDir, gbtn, srt};
        bRen = U.btn(this, "Adlandır", v -> { File f = oneSel(); if (f != null) rename(f); }, 11);
        bInfo = U.btn(this, "Bilgi", v -> { File f = oneSel(); if (f != null) info(f); }, 11);
        sl = new View[]{U.btn(this, "Kopyala", v -> clipSel(false), 11), U.btn(this, "Taşı", v -> clipSel(true), 11),
            U.btn(this, "Sil", v -> deleteSel(), 11), U.btn(this, "Paylaş", v -> shareSel(), 11), bRen, bInfo,
            U.btn(this, "Tümü", v -> selAll(), 11), U.btn(this, "İptal", v -> clearSel(), 11)};
        int m = U.dp(this, 6);
        for (View[] g : new View[][]{nrm, sl}) for (View x : g) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(m, 0, 0, 0);
            head.addView(x, lp);
        }
        csN = U.rect(U.CARD, U.dp(this, 12), 0, 0).getConstantState();
        csS = U.rect(0xFF0B6A7A, U.dp(this, 12), 0, 0).getConstantState();
        page.addView(head);

        la = new Ad(false); ga = new Ad(true);
        FrameLayout body = new FrameLayout(this);
        ll = new ListView(this);
        ll.setDivider(null);
        gv = new GridView(this);
        gv.setNumColumns(GridView.AUTO_FIT);
        gv.setColumnWidth(U.dp(this, 150));
        gv.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        gv.setHorizontalSpacing(U.dp(this, 10));
        gv.setVerticalSpacing(U.dp(this, 10));
        gv.setClipToPadding(false);
        gv.setDrawSelectorOnTop(true);
        AdapterView.OnItemClickListener cl = (a, v, i, id) -> { if (sel.isEmpty()) open(items.get(i)); else toggle(items.get(i)); };
        AdapterView.OnItemLongClickListener lc = (a, v, i, id) -> { toggle(items.get(i)); return true; };
        for (AbsListView x : new AbsListView[]{ll, gv}) {
            x.setOnItemClickListener(cl);
            x.setOnItemLongClickListener(lc);
            x.setSelector(U.rect(0x4400B8D4, U.dp(this, 10), U.dp(this, 2), U.ACC));
            body.addView(x, new FrameLayout.LayoutParams(-1, -1));
        }
        empty = new TextView(this);
        empty.setTextColor(U.SUB); empty.setTextSize(20); empty.setGravity(Gravity.CENTER);
        body.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, 0, 1f);
        bp.setMargins(0, U.dp(this, 10), 0, U.dp(this, 6));
        page.addView(body, bp);

        count = new TextView(this);
        count.setTextColor(U.SUB); count.setTextSize(13);
        page.addView(count);
        setContentView(page);
        mode();
        selUi();
        load(null);
    }

    @Override protected void onResume() {
        super.onResume();
        if (viewer == 0) return;
        ArrayList<File> l = viewer == 2 ? ImgActivity.list : VidActivity.list;
        int i = viewer == 2 ? ImgActivity.idx : VidActivity.idx;
        viewer = 0;
        if (l == null || i < 0 || i >= l.size()) return;
        File f = l.get(i);
        for (int j = 0; j < items.size(); j++) if (items.get(j).f.equals(f)) {
            lv.setSelection(j);
            lv.requestFocus();
            break;
        }
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void mode() {
        ll.setAdapter(grid ? null : la);
        gv.setAdapter(grid ? ga : null);
        ll.setVisibility(grid ? View.GONE : View.VISIBLE);
        gv.setVisibility(grid ? View.VISIBLE : View.GONE);
        lv = grid ? gv : ll;
        gbtn.setText(grid ? "Liste" : "Izgara");
    }

    void toggleGrid() {
        int sel = lv.getSelectedItemPosition();
        grid = !grid;
        sp.edit().putBoolean("grid", grid).apply();
        mode();
        lv.setSelection(sel < 0 ? 0 : sel);
        lv.requestFocus();
    }

    void done(File focus) {
        la.notifyDataSetChanged(); ga.notifyDataSetChanged();
        int sel = 0;
        if (focus != null) for (int i = 0; i < items.size(); i++) if (items.get(i).f.equals(focus)) { sel = i; break; }
        lv.setSelection(sel);
        lv.requestFocus();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setText(scanning ? "Taranıyor…" : "Dosya yok");
        count.setText(items.size() + " öğe  •  Uzun bas: seç  •  Menü: işlemler");
        selUi();
    }

    void refresh(File focus) { CC.clear(); load(focus); }

    void load(final File focus) {
        final int t = ++tok;
        sel.clear();
        if (cat == 0) {
            final File c = cur;
            path.setText(c.getPath());
            new Thread(() -> {
                File[] a = c.listFiles();
                ArrayList<E> r = new ArrayList<>();
                if (a != null) for (File f : a) if (f.getName().charAt(0) != '.') r.add(new E(f, false));
                sort(r, sort);
                runOnUiThread(() -> { if (t == tok) { items = r; done(focus); } });
            }).start();
            return;
        }
        ArrayList<E> c = CC.get(cat);
        items = c == null ? new ArrayList<E>() : new ArrayList<>(c);
        scanning = true;
        done(null);
        new Thread(() -> {
            ArrayList<E> r = new ArrayList<>();
            scan(Environment.getExternalStorageDirectory(), 0, r);
            sort(r, sort);
            CC.put(cat, r);
            runOnUiThread(() -> {
                scanning = false;
                if (t != tok) return;
                if (same(items, r)) { empty.setText("Dosya yok"); return; }
                int i = lv.getSelectedItemPosition();
                File f = i >= 0 && i < items.size() ? items.get(i).f : null;
                items = new ArrayList<>(r);
                done(f);
            });
        }).start();
    }

    static boolean same(ArrayList<E> a, ArrayList<E> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (a.get(i).mod != b.get(i).mod || !a.get(i).f.equals(b.get(i).f)) return false;
        return true;
    }

    void scan(File d, int depth, ArrayList<E> out) {
        File[] a = d.listFiles();
        if (a == null) return;
        for (File f : a) {
            String n = f.getName();
            if (n.charAt(0) == '.' || (depth == 0 && n.equals("Android"))) continue;
            int k = U.kind(n);
            if (k != 0) {
                if (cat == 1 ? k == 2 : cat == 2 ? k == 3 : (k == 4 || k == 7)) out.add(new E(f, true));
            } else if (depth < 12 && f.isDirectory()) scan(f, depth + 1, out);
        }
    }

    @Override public void onBackPressed() {
        if (!sel.isEmpty()) { clearSel(); return; }
        if (cat == 0 && !cur.equals(root) && cur.getParentFile() != null) {
            File prev = cur;
            cur = cur.getParentFile();
            load(prev);
        } else super.onBackPressed();
    }

    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (k == KeyEvent.KEYCODE_MENU) {
            int i = lv.getSelectedItemPosition();
            if (sel.isEmpty()) {
                if (i < 0 || i >= items.size()) return true;
                sel.add(items.get(i).f);
                selUi();
                notifyAd();
            }
            selMenu();
            return true;
        }
        return super.onKeyDown(k, e);
    }

    void open(E e) {
        File f = e.f;
        if (e.dir) { cur = f; load(null); return; }
        if (e.type == 2 || e.type == 3) {
            ArrayList<File> l = new ArrayList<>(); int k = 0;
            for (E x : items) if (x.type == e.type) { if (x == e) k = l.size(); l.add(x.f); }
            viewer = e.type;
            if (e.type == 2) { ImgActivity.list = l; ImgActivity.idx = k; startActivity(new Intent(this, ImgActivity.class)); }
            else { VidActivity.list = l; VidActivity.idx = k; startActivity(new Intent(this, VidActivity.class)); }
        } else if (e.type == 4) {
            startActivity(new Intent(this, PdfActivity.class).putExtra("p", f.getPath()));
        } else openExt(f, e.type == 5);
    }

    void openExt(File f, boolean apk) {
        if (apk && Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            toast("Önce bu uygulamaya \"Bilinmeyen uygulamaları yükle\" izni ver, sonra tekrar aç");
            try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))); } catch (Exception e) { }
            return;
        }
        Intent in = new Intent(Intent.ACTION_VIEW);
        in.setDataAndType(FP.uri(f), apk ? "application/vnd.android.package-archive" : FP.mime(f));
        in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(in); } catch (Exception e) { toast(apk ? "Yükleyici bulunamadı" : "Bu dosyayı açacak uygulama yok"); }
    }

    AlertDialog.Builder dlg() { return new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK); }

    void notifyAd() { (grid ? ga : la).notifyDataSetChanged(); }

    void selUi() {
        boolean m = !sel.isEmpty();
        for (View x : nrm) x.setVisibility(m ? View.GONE : View.VISIBLE);
        for (View x : sl) x.setVisibility(m ? View.VISIBLE : View.GONE);
        if (m) {
            int v = sel.size() == 1 ? View.VISIBLE : View.GONE;
            bRen.setVisibility(v); bInfo.setVisibility(v);
            path.setText(sel.size() + " seçili");
        } else {
            path.setText(cat == 0 ? cur.getPath() : ttl);
            newDir.setVisibility(cat == 0 ? View.VISIBLE : View.GONE);
            paste.setVisibility(clip != null && cat == 0 ? View.VISIBLE : View.GONE);
        }
    }

    void toggle(E e) {
        if (!sel.remove(e.f)) sel.add(e.f);
        selUi(); notifyAd();
    }

    void selAll() { for (E e : items) sel.add(e.f); selUi(); notifyAd(); }
    void clearSel() { sel.clear(); selUi(); notifyAd(); }

    ArrayList<File> selList() {
        ArrayList<File> l = new ArrayList<>();
        for (E e : items) if (sel.contains(e.f)) l.add(e.f);
        return l;
    }

    File oneSel() { ArrayList<File> l = selList(); return l.size() == 1 ? l.get(0) : null; }

    void clipSel(boolean mv) {
        ArrayList<File> l = selList();
        if (l.isEmpty()) return;
        clip = l; clipMove = mv;
        sel.clear(); selUi(); notifyAd();
        toast(l.size() + (mv ? " öğe taşınacak" : " öğe kopyalandı") + (cat == 0 ? ". Hedef klasörde \"Yapıştır\"a bas" : ". Bir klasör açıp \"Yapıştır\"a bas"));
    }

    void selMenu() {
        final ArrayList<String> o = new ArrayList<>();
        o.add("Kopyala"); o.add("Taşı"); o.add("Sil"); o.add("Paylaş");
        if (sel.size() == 1) { o.add("Yeniden adlandır"); o.add("Bilgi"); }
        o.add("Tümünü seç"); o.add("Seçimi kaldır");
        dlg().setTitle(sel.size() + " öğe seçili").setItems(o.toArray(new String[0]), (d, i) -> {
            switch (o.get(i)) {
                case "Kopyala": clipSel(false); break;
                case "Taşı": clipSel(true); break;
                case "Sil": deleteSel(); break;
                case "Paylaş": shareSel(); break;
                case "Yeniden adlandır": { File f = oneSel(); if (f != null) rename(f); break; }
                case "Bilgi": { File f = oneSel(); if (f != null) info(f); break; }
                case "Tümünü seç": selAll(); break;
                default: clearSel();
            }
        }).show();
    }

    void rename(final File f) {
        final EditText et = new EditText(this);
        et.setText(f.getName()); et.setSingleLine(true);
        dlg().setTitle("Yeniden adlandır").setView(et).setNegativeButton("İptal", null)
            .setPositiveButton("Tamam", (d, w) -> {
                String n = et.getText().toString().trim();
                File t = new File(f.getParentFile(), n);
                if (n.isEmpty() || n.contains("/")) toast("Geçersiz ad");
                else if (t.exists()) toast("Bu ad zaten var");
                else if (f.renameTo(t)) refresh(t);
                else toast("Yeniden adlandırılamadı");
            }).show();
    }

    void newFolder() {
        final EditText et = new EditText(this);
        et.setText("Yeni klasör"); et.setSingleLine(true);
        dlg().setTitle("Yeni klasör").setView(et).setNegativeButton("İptal", null)
            .setPositiveButton("Oluştur", (d, w) -> {
                File t = new File(cur, et.getText().toString().trim());
                if (t.exists() || !t.mkdirs()) toast("Oluşturulamadı"); else refresh(t);
            }).show();
    }

    void deleteSel() {
        final ArrayList<File> l = selList();
        if (l.isEmpty()) return;
        dlg().setTitle(l.size() == 1 ? "Silinsin mi?" : l.size() + " öğe silinsin mi?")
            .setMessage(l.size() == 1 ? l.get(0).getName() : "Seçili dosya ve klasörler kalıcı olarak silinecek")
            .setNegativeButton("İptal", null)
            .setPositiveButton("Sil", (d, w) -> new Thread(() -> {
                for (File f : l) U.del(f);
                runOnUiThread(() -> {
                    if (clip != null) { clip.removeAll(l); if (clip.isEmpty()) clip = null; }
                    refresh(null);
                    toast("Silindi");
                });
            }).start()).show();
    }

    void paste() {
        if (clip == null || clip.isEmpty() || cat != 0) return;
        final ArrayList<File> src = new ArrayList<>(clip);
        final boolean mv = clipMove;
        final File dir = cur;
        for (File s : src) if (s.isDirectory() && (dir.getPath() + "/").startsWith(s.getPath() + "/")) { toast("Klasör kendi içine yapıştırılamaz"); return; }
        toast("İşleniyor…");
        new Thread(() -> {
            int ok = 0;
            File last = null;
            for (File s : src) {
                try {
                    File d = U.uniq(dir, s.getName());
                    if (mv) { if (!s.renameTo(d)) { U.copy(s, d); U.del(s); } }
                    else U.copy(s, d);
                    ok++; last = d;
                } catch (Exception e) { }
            }
            final int n = ok;
            final File lf = last;
            runOnUiThread(() -> {
                toast(n == src.size() ? "Tamamlandı" : n + "/" + src.size() + " tamamlandı");
                if (mv) clip = null;
                refresh(lf);
            });
        }).start();
    }

    void shareSel() {
        ArrayList<Uri> u = new ArrayList<>();
        String mt = null;
        for (File f : selList()) {
            if (f.isDirectory()) continue;
            u.add(FP.uri(f));
            String m = FP.mime(f);
            mt = mt == null ? m : mt.equals(m) ? mt : "*/*";
        }
        if (u.isEmpty()) { toast("Klasör paylaşılamaz"); return; }
        Intent in;
        if (u.size() == 1) { in = new Intent(Intent.ACTION_SEND); in.putExtra(Intent.EXTRA_STREAM, u.get(0)); }
        else { in = new Intent(Intent.ACTION_SEND_MULTIPLE); in.putParcelableArrayListExtra(Intent.EXTRA_STREAM, u); }
        in.setType(mt).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(Intent.createChooser(in, "Paylaş")); } catch (Exception e) { toast("Paylaşılamadı"); }
    }

    void info(final File f) {
        final String base = "Konum: " + f.getParent() + "\nTür: " + (f.isDirectory() ? "Klasör" : f.getName().contains(".") ? U.ext(f.getName()).toUpperCase() : "Dosya")
            + "\nDeğiştirilme: " + U.date(f.lastModified()) + "\nOkuma/Yazma: " + (f.canRead() ? "E" : "H") + "/" + (f.canWrite() ? "E" : "H");
        final AlertDialog d = dlg().setTitle(f.getName()).setMessage(base + "\nBoyut: hesaplanıyor…").setPositiveButton("Tamam", null).show();
        new Thread(() -> {
            long s = U.len(f);
            String extra = "";
            if (f.isDirectory()) { String[] a = f.list(); extra = "\nÖğe sayısı: " + (a == null ? 0 : a.length); }
            final String msg = base + "\nBoyut: " + U.size(s) + extra;
            runOnUiThread(() -> d.setMessage(msg));
        }).start();
    }

    void sortDialog() {
        dlg().setTitle("Sırala").setItems(new String[]{"Ada göre", "Tarihe göre (yeni)", "Boyuta göre"}, (d, i) -> {
            sort = i;
            int p = lv.getSelectedItemPosition();
            File f = p >= 0 && p < items.size() ? items.get(p).f : null;
            sort(items, sort);
            done(f);
        }).show();
    }

    String sub(E e) {
        if (e.sub == null) {
            File pf = e.f.getParentFile();
            e.sub = (cat != 0 && pf != null ? pf.getName() + "  •  " : "") + (e.dir ? "" : U.size(e.size) + "  •  ") + U.date(e.mod);
        }
        return e.sub;
    }

    static final class H { TextView ic, nm, sb; ImageView th; }

    class Ad extends BaseAdapter {
        final boolean g;
        Ad(boolean g) { this.g = g; }
        public int getCount() { return items.size(); }
        public Object getItem(int i) { return items.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int i, View v, ViewGroup parent) {
            Context c = BrowseActivity.this;
            H h;
            if (v == null) { h = new H(); v = g ? cell(c, h) : row(c, h); v.setTag(h); }
            else h = (H) v.getTag();
            E e = items.get(i);
            boolean on = sel.contains(e.f);
            h.ic.setText(IC[e.type]);
            h.nm.setText(on ? "✓ " + e.name : e.name);
            if (g) v.setBackground((on ? csS : csN).newDrawable()); else v.setBackgroundColor(on ? 0x4400B8D4 : 0);
            if (!g) h.sb.setText(sub(e));
            if (thumbs && (e.type == 2 || e.type == 3)) {
                String k = e.f.getPath();
                h.th.setTag(k);
                Th.load(h.th, h.ic, k, e.type == 3, U.dp(c, g ? 150 : 56));
            } else {
                h.th.setTag(null);
                h.th.setVisibility(View.GONE);
                h.ic.setVisibility(View.VISIBLE);
            }
            return v;
        }

        FrameLayout box(Context c, H h, int ics) {
            FrameLayout b = new FrameLayout(c);
            h.ic = new TextView(c); h.ic.setTextSize(ics); h.ic.setGravity(Gravity.CENTER);
            h.th = new ImageView(c); h.th.setScaleType(ImageView.ScaleType.CENTER_CROP);
            b.addView(h.th, new FrameLayout.LayoutParams(-1, -1));
            b.addView(h.ic, new FrameLayout.LayoutParams(-1, -1));
            return b;
        }

        View row(Context c, H h) {
            LinearLayout r = new LinearLayout(c);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(U.dp(c, 14), U.dp(c, 8), U.dp(c, 14), U.dp(c, 8));
            r.addView(box(c, h, 26), new LinearLayout.LayoutParams(U.dp(c, 56), U.dp(c, 42)));
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(U.dp(c, 12), 0, 0, 0);
            h.nm = new TextView(c); h.nm.setTextSize(18); h.nm.setTextColor(U.TXT); h.nm.setSingleLine(true); h.nm.setEllipsize(TextUtils.TruncateAt.END);
            h.sb = new TextView(c); h.sb.setTextSize(13); h.sb.setTextColor(U.SUB); h.sb.setSingleLine(true);
            col.addView(h.nm); col.addView(h.sb);
            r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            return r;
        }

        View cell(Context c, H h) {
            LinearLayout r = new LinearLayout(c);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setPadding(U.dp(c, 6), U.dp(c, 6), U.dp(c, 6), U.dp(c, 6));
            r.setBackground(U.rect(U.CARD, U.dp(c, 12), 0, 0));
            r.setLayoutParams(new AbsListView.LayoutParams(-1, U.dp(c, 148)));
            r.addView(box(c, h, 42), new LinearLayout.LayoutParams(-1, U.dp(c, 96)));
            h.nm = new TextView(c); h.nm.setTextSize(13); h.nm.setTextColor(U.TXT); h.nm.setMaxLines(2); h.nm.setEllipsize(TextUtils.TruncateAt.END); h.nm.setGravity(Gravity.CENTER);
            h.nm.setPadding(0, U.dp(c, 4), 0, 0);
            r.addView(h.nm, new LinearLayout.LayoutParams(-1, -2));
            return r;
        }
    }
}
