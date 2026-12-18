package com.campusdesk.app.ui.notes;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.text.Editable;
import android.text.Spannable;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;
import android.text.style.UnderlineSpan;

import androidx.core.content.FileProvider;
import androidx.core.text.HtmlCompat;

import com.campusdesk.app.data.entity.NoteEntity;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Rich-text span manipulation, HTML persistence, template generation,
 * word/character counting, and TXT / Markdown / PDF export helpers.
 */
public final class RichTextHelper {

    private RichTextHelper() {}

    public static String toHtml(Spanned text) {
        if (text == null) return "";
        return HtmlCompat.toHtml(text, HtmlCompat.TO_HTML_PARAGRAPH_LINES_INDIVIDUAL);
    }

    public static Spanned fromHtml(String html) {
        if (html == null || html.isEmpty()) return HtmlCompat.fromHtml("", HtmlCompat.FROM_HTML_MODE_COMPACT);
        return HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT);
    }

    public static String toPlainText(String htmlOrPlain) {
        if (htmlOrPlain == null) return "";
        return fromHtml(htmlOrPlain).toString().trim();
    }

    public static int countWords(String text) {
        if (text == null) return 0;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return 0;
        return trimmed.split("\\s+").length;
    }

    public static int countChars(String text) {
        return text == null ? 0 : text.length();
    }

    public static void toggleBold(Editable ed, int start, int end) {
        toggleStyleSpan(ed, start, end, Typeface.BOLD);
    }

    public static void toggleItalic(Editable ed, int start, int end) {
        toggleStyleSpan(ed, start, end, Typeface.ITALIC);
    }

    private static void toggleStyleSpan(Editable ed, int start, int end, int style) {
        if (start >= end) return;
        StyleSpan[] existing = ed.getSpans(start, end, StyleSpan.class);
        boolean removed = false;
        for (StyleSpan s : existing) {
            if (s.getStyle() == style) {
                ed.removeSpan(s);
                removed = true;
            }
        }
        if (!removed) {
            ed.setSpan(new StyleSpan(style), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    public static void toggleUnderline(Editable ed, int start, int end) {
        if (start >= end) return;
        UnderlineSpan[] existing = ed.getSpans(start, end, UnderlineSpan.class);
        if (existing.length > 0) {
            for (UnderlineSpan s : existing) ed.removeSpan(s);
        } else {
            ed.setSpan(new UnderlineSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    public static void toggleStrike(Editable ed, int start, int end) {
        if (start >= end) return;
        StrikethroughSpan[] existing = ed.getSpans(start, end, StrikethroughSpan.class);
        if (existing.length > 0) {
            for (StrikethroughSpan s : existing) ed.removeSpan(s);
        } else {
            ed.setSpan(new StrikethroughSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    public static void toggleHighlight(Editable ed, int start, int end, int color) {
        if (start >= end) return;
        BackgroundColorSpan[] existing = ed.getSpans(start, end, BackgroundColorSpan.class);
        if (existing.length > 0) {
            for (BackgroundColorSpan s : existing) ed.removeSpan(s);
        } else {
            ed.setSpan(new BackgroundColorSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    public static void applyHeading(Editable ed, int start, int end, float sizeScale) {
        if (start >= end) return;
        RelativeSizeSpan[] existing = ed.getSpans(start, end, RelativeSizeSpan.class);
        if (existing.length > 0) {
            for (RelativeSizeSpan s : existing) ed.removeSpan(s);
        } else {
            ed.setSpan(new RelativeSizeSpan(sizeScale), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            ed.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    public static void applyCodeBlock(Editable ed, int start, int end) {
        if (start >= end) return;
        TypefaceSpan[] existing = ed.getSpans(start, end, TypefaceSpan.class);
        if (existing.length > 0) {
            for (TypefaceSpan s : existing) ed.removeSpan(s);
        } else {
            ed.setSpan(new TypefaceSpan("monospace"), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    public static void applyLink(Editable ed, int start, int end, String url) {
        if (start >= end || url == null || url.trim().isEmpty()) return;
        ed.setSpan(new URLSpan(url.trim()), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    public static void insertLinePrefix(Editable ed, int cursorPos, String prefix) {
        int pos = Math.max(0, Math.min(cursorPos, ed.length()));
        int lineStart = pos;
        while (lineStart > 0 && ed.charAt(lineStart - 1) != '\n') {
            lineStart--;
        }
        ed.insert(lineStart, prefix);
    }

    public static String getTemplateHtml(String noteType) {
        if (NoteEntity.TYPE_LECTURE.equals(noteType)) {
            return "<h2>Lecture Topic</h2><p><b>Course:</b> <br><b>Date:</b> </p>"
                    + "<h3>Key Concepts</h3><ul><li></li></ul>"
                    + "<h3>Questions / Follow-up</h3><p>☐ Review before next class</p>";
        } else if (NoteEntity.TYPE_STUDY.equals(noteType)) {
            return "<h2>Study Summary</h2><p><b>Objective:</b> </p>"
                    + "<h3>Core Definitions</h3><ul><li></li></ul>"
                    + "<h3>Practice Problems</h3><p>☐ Solve 3 examples</p>";
        } else if (NoteEntity.TYPE_JOURNAL.equals(noteType)) {
            return "<h2>Daily Reflection</h2><p><b>Focus today:</b> </p>"
                    + "<p><b>What went well:</b> </p>"
                    + "<p><b>What I will adjust tomorrow:</b> </p>";
        } else if (NoteEntity.TYPE_PROJECT.equals(noteType)) {
            return "<h2>Project Plan</h2><p><b>Goal:</b> </p>"
                    + "<h3>Milestones</h3><p>☐ Scope &amp; requirements<br>☐ Core implementation<br>☐ Verification</p>";
        } else if (NoteEntity.TYPE_BOOK.equals(noteType)) {
            return "<h2>Book Summary</h2><p><b>Title &amp; Author:</b> </p>"
                    + "<h3>Big Ideas</h3><ul><li></li></ul>"
                    + "<h3>Actionable Takeaway</h3><p></p>";
        } else if (NoteEntity.TYPE_CODE.equals(noteType)) {
            return "<h2>Code Snippet</h2><p><b>Language / Purpose:</b> </p>"
                    + "<pre><code>// paste or write snippet here\n</code></pre>";
        } else if (NoteEntity.TYPE_LOG.equals(noteType)) {
            return "<h3>Daily Log</h3><p>☐ Morning priority<br>☐ Afternoon block<br>☐ Evening review</p>";
        } else if (NoteEntity.TYPE_CHECKLIST.equals(noteType)) {
            return "<p>☐ First item<br>☐ Second item<br>☐ Third item</p>";
        }
        return "";
    }

    public static void shareExportedNote(Context context, NoteEntity note, String format) throws Exception {
        File dir = new File(context.getCacheDir(), "backups");
        if (!dir.exists()) dir.mkdirs();

        String safeName = (note.title == null || note.title.trim().isEmpty() ? "note" : note.title.trim())
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        String plain = toPlainText(note.contentHtml);
        File outFile;
        String mime;

        if ("PDF".equals(format)) {
            outFile = new File(dir, safeName + ".pdf");
            mime = "application/pdf";
            writePdf(outFile, note.title == null ? "Untitled Note" : note.title, plain);
        } else if ("MD".equals(format)) {
            outFile = new File(dir, safeName + ".md");
            mime = "text/markdown";
            String md = "# " + (note.title == null ? "Untitled" : note.title)
                    + (note.tagsCsv == null || note.tagsCsv.isEmpty() ? "" : "\n\nTags: " + note.tagsCsv)
                    + "\n\n" + plain + "\n";
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                fos.write(md.getBytes(StandardCharsets.UTF_8));
            }
        } else {
            outFile = new File(dir, safeName + ".txt");
            mime = "text/plain";
            String txt = (note.title == null ? "Untitled" : note.title) + "\n\n" + plain + "\n";
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                fos.write(txt.getBytes(StandardCharsets.UTF_8));
            }
        }

        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", outFile);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mime);
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(intent, "Export Note (" + format + ")"));
    }

    private static void writePdf(File outFile, String title, String body) throws Exception {
        PdfDocument doc = new PdfDocument();
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(Color.BLACK);
        titlePaint.setTextSize(18f);
        titlePaint.setFakeBoldText(true);

        Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(Color.DKGRAY);
        bodyPaint.setTextSize(12f);

        int pageWidth = 595;
        int pageHeight = 842;
        int margin = 40;
        int maxLineWidth = pageWidth - margin * 2;

        PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
        PdfDocument.Page page = doc.startPage(info);
        Canvas canvas = page.getCanvas();

        float y = margin + 18f;
        canvas.drawText(title, margin, y, titlePaint);
        y += 28f;

        String[] paragraphs = body.split("\n");
        int pageNum = 1;
        for (String para : paragraphs) {
            if (para.isEmpty()) {
                y += 14f;
                continue;
            }
            int idx = 0;
            while (idx < para.length()) {
                int count = bodyPaint.breakText(para, idx, para.length(), true, maxLineWidth, null);
                if (count <= 0) count = 1;
                if (y > pageHeight - margin) {
                    doc.finishPage(page);
                    pageNum++;
                    page = doc.startPage(new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create());
                    canvas = page.getCanvas();
                    y = margin + 12f;
                }
                canvas.drawText(para.substring(idx, idx + count), margin, y, bodyPaint);
                y += 18f;
                idx += count;
            }
        }
        doc.finishPage(page);
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            doc.writeTo(fos);
        }
        doc.close();
    }
}
