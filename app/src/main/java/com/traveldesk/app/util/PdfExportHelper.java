package com.traveldesk.app.util;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripWithDetails;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Utility for generating and exporting client file PDF documents (EXT-03).
 * Exports client identity (with masked sensitive passport number per CLI-09),
 * trips summary table, payment installments history, and saved AI suggestions.
 */
public final class PdfExportHelper {

    private static final int PAGE_WIDTH = 595;   // A4 width in points
    private static final int PAGE_HEIGHT = 842;  // A4 height in points
    private static final int MARGIN = 36;
    private static final int CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2);

    private PdfExportHelper() {
        // Utility class
    }

    /**
     * Generates a PDF file summarizing the client's file and opens the system share/view sheet.
     */
    public static File generateClientPdf(@NonNull Context context,
                                         @NonNull Client client,
                                         @Nullable List<TripWithDetails> trips,
                                         @Nullable List<Payment> payments,
                                         @Nullable List<AISuggestion> suggestions) throws IOException {

        PdfDocument document = new PdfDocument();
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create();
        PdfDocument.Page page = document.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        Paint paint = new Paint();
        paint.setAntiAlias(true);

        // Header Background
        paint.setColor(Color.parseColor("#0B1220"));
        canvas.drawRect(0, 0, PAGE_WIDTH, 80, paint);

        // Header Brand Title (with configured Agency Name from Settings)
        com.traveldesk.app.data.preferences.AppPreferences prefs =
                new com.traveldesk.app.data.preferences.AppPreferences(context);
        String agencyTitle = prefs.getAgencyName();
        String agencyPhone = prefs.getAgencyPhone();
        String subtitle = agencyPhone.isEmpty()
                ? "Smart Travel Agency Management · Client Dossier"
                : "Tel: " + agencyPhone + " · Client Dossier";

        paint.setColor(Color.WHITE);
        paint.setTextSize(20f);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText(agencyTitle, MARGIN, 42, paint);

        paint.setTextSize(10f);
        paint.setColor(Color.parseColor("#A3AEC5"));
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        canvas.drawText(subtitle, MARGIN, 60, paint);

        // Export Date
        String dateStr = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(new Date());
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("Exported: " + dateStr, PAGE_WIDTH - MARGIN, 50, paint);
        paint.setTextAlign(Paint.Align.LEFT);

        int y = 110;

        // 1. Client Identity Card
        paint.setColor(Color.parseColor("#F1F3F9"));
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 100, 8, 8, paint);

        paint.setColor(Color.parseColor("#0B1220"));
        paint.setTextSize(14f);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        String name = client.getFullName() != null ? client.getFullName() : "Client File";
        canvas.drawText(name, MARGIN + 16, y + 24, paint);

        paint.setTextSize(10f);
        paint.setColor(Color.parseColor("#44506A"));
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));

        String phone = client.getPhone() != null ? client.getPhone() : "-";
        String city = client.getCity() != null ? client.getCity() : "-";
        String email = client.getEmail() != null && !client.getEmail().isEmpty() ? client.getEmail() : "No email";
        String rawPassport = client.getPassportNumber();
        String passport = "Not provided";
        if (rawPassport != null && !rawPassport.trim().isEmpty()) {
            rawPassport = rawPassport.trim();
            if (rawPassport.length() > 3) {
                int maskLen = rawPassport.length() - 3;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < maskLen; i++) sb.append("•");
                sb.append(rawPassport.substring(maskLen));
                passport = sb.toString();
            } else {
                passport = rawPassport;
            }
        }

        canvas.drawText("Phone: " + phone + "  |  City: " + city + "  |  Email: " + email, MARGIN + 16, y + 46, paint);
        canvas.drawText("Passport: " + passport + " (Masked for privacy)", MARGIN + 16, y + 64, paint);

        String tastes = (client.getTastes() != null && !client.getTastes().isEmpty())
                ? String.join(", ", client.getTastes()) : "None specified";
        canvas.drawText("Travel Preferences: " + tastes, MARGIN + 16, y + 82, paint);

        y += 125;

        // 2. Trips Section
        paint.setColor(Color.parseColor("#0B1220"));
        paint.setTextSize(13f);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText("Trips & Bookings Summary", MARGIN, y, paint);
        y += 16;

        // Table Header
        paint.setColor(Color.parseColor("#E3E7F0"));
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20, paint);
        paint.setColor(Color.parseColor("#44506A"));
        paint.setTextSize(9f);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText("Destination", MARGIN + 8, y + 14, paint);
        canvas.drawText("Dates", MARGIN + 130, y + 14, paint);
        canvas.drawText("Total Price", MARGIN + 250, y + 14, paint);
        canvas.drawText("Paid", MARGIN + 330, y + 14, paint);
        canvas.drawText("Remaining", MARGIN + 400, y + 14, paint);
        canvas.drawText("Status", MARGIN + 470, y + 14, paint);
        y += 22;

        SimpleDateFormat dateFmt = new SimpleDateFormat("dd/MM/yyyy", Locale.US);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));

        BigDecimal totalAllTrips = BigDecimal.ZERO;
        BigDecimal paidAllTrips = BigDecimal.ZERO;

        if (trips != null && !trips.isEmpty()) {
            for (TripWithDetails item : trips) {
                if (item == null || item.getTrip() == null) continue;
                Trip trip = item.getTrip();

                totalAllTrips = totalAllTrips.add(trip.getTotalPrice() != null ? trip.getTotalPrice() : BigDecimal.ZERO);
                paidAllTrips = paidAllTrips.add(trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO);

                paint.setColor(Color.parseColor("#0B1220"));
                String dest = (trip.getCity() != null ? trip.getCity() : "") +
                        (trip.getCountry() != null ? ", " + trip.getCountry() : "");
                canvas.drawText(truncate(dest, 18), MARGIN + 8, y + 12, paint);

                String dep = trip.getDepartureDate() != null ? dateFmt.format(trip.getDepartureDate()) : "-";
                String ret = trip.getReturnDate() != null ? dateFmt.format(trip.getReturnDate()) : "-";
                canvas.drawText(dep + " - " + ret, MARGIN + 130, y + 12, paint);

                canvas.drawText(formatCurrency(trip.getTotalPrice()), MARGIN + 250, y + 12, paint);
                canvas.drawText(formatCurrency(trip.getPaidAmount()), MARGIN + 330, y + 12, paint);
                canvas.drawText(formatCurrency(item.getRemainingBalance()), MARGIN + 400, y + 12, paint);

                String status = trip.getStatus() != null ? trip.getStatus().name() : "PENDING";
                if (item.isLate()) status = "LATE";
                canvas.drawText(status, MARGIN + 470, y + 12, paint);

                y += 18;
                paint.setColor(Color.parseColor("#E3E7F0"));
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paint);
                y += 4;
            }
        } else {
            paint.setColor(Color.parseColor("#5A6478"));
            canvas.drawText("No trips recorded for this client.", MARGIN + 8, y + 14, paint);
            y += 24;
        }

        y += 15;

        // 3. Payment Installments Section
        paint.setColor(Color.parseColor("#0B1220"));
        paint.setTextSize(13f);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText("Recent Payment Installments", MARGIN, y, paint);
        y += 16;

        paint.setColor(Color.parseColor("#E3E7F0"));
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20, paint);
        paint.setColor(Color.parseColor("#44506A"));
        paint.setTextSize(9f);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText("Payment Date", MARGIN + 8, y + 14, paint);
        canvas.drawText("Payment Method", MARGIN + 150, y + 14, paint);
        canvas.drawText("Amount (TND)", MARGIN + 320, y + 14, paint);
        y += 22;

        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        if (payments != null && !payments.isEmpty()) {
            int count = 0;
            for (Payment p : payments) {
                if (count++ >= 8) break; // Keep inside A4 single page
                paint.setColor(Color.parseColor("#0B1220"));

                String pDate = p.getDate() != null ? dateFmt.format(p.getDate()) : "-";
                String pMethod = p.getMethod() != null ? p.getMethod().name() : "CASH";
                String pAmount = formatCurrency(p.getAmount());

                canvas.drawText(pDate, MARGIN + 8, y + 12, paint);
                canvas.drawText(pMethod, MARGIN + 150, y + 12, paint);
                canvas.drawText(pAmount, MARGIN + 320, y + 12, paint);

                y += 18;
                paint.setColor(Color.parseColor("#E3E7F0"));
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paint);
                y += 4;
            }
        } else {
            paint.setColor(Color.parseColor("#5A6478"));
            canvas.drawText("No installment payments recorded yet.", MARGIN + 8, y + 14, paint);
            y += 24;
        }

        y += 15;

        // 4. Saved AI Recommendations
        if (suggestions != null && !suggestions.isEmpty()) {
            paint.setColor(Color.parseColor("#0B1220"));
            paint.setTextSize(13f);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            canvas.drawText("Saved AI Destination Ideas", MARGIN, y, paint);
            y += 16;

            paint.setTextSize(9f);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
            int sCount = 0;
            for (AISuggestion s : suggestions) {
                if (sCount++ >= 3) break;
                paint.setColor(Color.parseColor("#0B1220"));
                String sDest = (s.getCity() != null ? s.getCity() : "") + ", " + (s.getCountry() != null ? s.getCountry() : "");
                String sPrice = formatCurrency(s.getEstimatedPrice());
                String status = s.isConverted() ? "Converted to Trip" : "Saved Idea";

                canvas.drawText("• " + sDest + " (" + sPrice + ") - " + status, MARGIN + 8, y + 12, paint);
                y += 16;
            }
        }

        // Footer
        paint.setColor(Color.parseColor("#A3AEC5"));
        paint.setTextSize(8f);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("TravelDesk Agency Software · Confidential Client File · Amounts in Tunisian Dinars (TND)",
                PAGE_WIDTH / 2f, PAGE_HEIGHT - 20, paint);

        document.finishPage(page);

        // Write to cache directory
        File cacheDir = context.getExternalCacheDir() != null ? context.getExternalCacheDir() : context.getCacheDir();
        File reportFile = new File(cacheDir, "client_file_" + sanitizeFileName(name) + ".pdf");

        try (FileOutputStream fos = new FileOutputStream(reportFile)) {
            document.writeTo(fos);
        } finally {
            document.close();
        }

        return reportFile;
    }

    /**
     * Launches the system view/share sheet for the generated PDF file.
     */
    public static void openOrSharePdf(@NonNull Context context, @NonNull File pdfFile) {
        try {
            Uri contentUri = FileProvider.getUriForFile(
                    context,
                    context.getPackageName() + ".fileprovider",
                    pdfFile
            );

            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
            viewIntent.setDataAndType(contentUri, "application/pdf");
            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            Intent sendIntent = new Intent(Intent.ACTION_SEND);
            sendIntent.setType("application/pdf");
            sendIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
            sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            Intent chooser = Intent.createChooser(sendIntent, "Share or Open Client PDF");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(chooser);

        } catch (Exception e) {
            Toast.makeText(context, "Could not open PDF viewer: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static String formatCurrency(@Nullable BigDecimal amount) {
        if (amount == null) return "0 TND";
        DecimalFormat df = new DecimalFormat("#,##0", new DecimalFormatSymbols(Locale.US));
        return df.format(amount) + " TND";
    }

    private static String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() > max ? text.substring(0, max - 1) + "…" : text;
    }

    private static String sanitizeFileName(String name) {
        if (name == null) return "export";
        return name.replaceAll("[^a-zA-Z0-9_-]", "_");
    }
}
