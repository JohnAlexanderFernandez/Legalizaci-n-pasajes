package com.pasajes.legalizacion;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int NOTIFICATION_PERMISSION_REQUEST = 1001;
    private static final int INK = 0xFF173844;
    private static final int MUTED = 0xFF607780;
    private static final int ACCENT = 0xFF176B87;
    private static final int PAGE_WIDTH = 612;
    private static final int PAGE_HEIGHT = 792;
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", new Locale("es", "CO"));

    private TravelDatabase database;
    private EditText employeeInput;
    private EditText advanceInput;
    private Switch advanceToggle;
    private LinearLayout advanceFields;
    private String advanceDate = LocalDate.now().format(ISO_DATE);
    private String tripDate = LocalDate.now().format(ISO_DATE);
    private String reportStart = LocalDate.now().minusDays(14).format(ISO_DATE);
    private String reportEnd = LocalDate.now().format(ISO_DATE);
    private Button advanceDateButton;
    private Button tripDateButton;
    private Button reportStartButton;
    private Button reportEndButton;
    private TextView tripsSummary;
    private LinearLayout tripsList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        database = new TravelDatabase(this);
        buildScreen();
        loadProfile();
        refreshTrips();
        AppUpdateService.schedulePeriodicCheck(this);
        AppUpdateService.checkForUpdates(this);
        requestNotificationPermission();
    }

    @Override
    protected void onDestroy() {
        database.close();
        super.onDestroy();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFFF2F6F7);
        scroll.setFitsSystemWindows(true);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(content);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.excel_logo);
        logo.setContentDescription("Logo de Procytec");
        logo.setScaleType(ImageView.ScaleType.FIT_START);
        content.addView(logo, params(dp(210), dp(54)));

        TextView title = text("Legalización de pasajes", 25, INK, true);
        content.addView(title);
        TextView subtitle = text("Registra tus transportes y genera el formato quincenal en PDF.", 14, MUTED, false);
        LinearLayout.LayoutParams subtitleParams = params(ViewGroup.LayoutParams.MATCH_PARENT, -2);
        subtitleParams.topMargin = dp(6);
        content.addView(subtitle, subtitleParams);

        LinearLayout savedTrips = section(content, "Pasajes guardados");
        tripsSummary = text("", 13, MUTED, true);
        savedTrips.addView(tripsSummary);
        tripsList = new LinearLayout(this);
        tripsList.setOrientation(LinearLayout.VERTICAL);
        savedTrips.addView(tripsList);

        LinearLayout profile = section(content, "Datos de legalización");
        employeeInput = input("Nombre del empleado");
        profile.addView(fieldLabel("Nombre empleado"));
        profile.addView(employeeInput, fieldParams());

        advanceToggle = new Switch(this);
        advanceToggle.setText("¿Hubo anticipo?");
        advanceToggle.setTextSize(15);
        advanceToggle.setTextColor(INK);
        profile.addView(advanceToggle, fieldParams());

        advanceFields = new LinearLayout(this);
        advanceFields.setOrientation(LinearLayout.VERTICAL);
        profile.addView(advanceFields);
        advanceToggle.setOnCheckedChangeListener((button, checked) -> {
            advanceFields.setVisibility(checked ? View.VISIBLE : View.GONE);
            if (checked && advanceDate.isEmpty()) {
                advanceDate = LocalDate.now().format(ISO_DATE);
                advanceDateButton.setText(displayDate(advanceDate));
            }
        });

        advanceInput = input("Valor del anticipo");
        advanceInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        advanceFields.addView(fieldLabel("Valor del anticipo"));
        advanceFields.addView(advanceInput, fieldParams());

        advanceFields.addView(fieldLabel("Fecha anticipo dinero"));
        advanceDateButton = dateButton(advanceDate);
        advanceFields.addView(advanceDateButton, fieldParams());
        advanceFields.setVisibility(View.GONE);

        Button saveProfile = button("Guardar datos");
        saveProfile.setOnClickListener(view -> saveProfile(true));
        profile.addView(saveProfile, fieldParams());

        LinearLayout report = section(content, "Reporte de 15 días");
        TextView reportHint = text("Selecciona el período que vas a legalizar. El PDF conserva los campos del Excel.", 13, MUTED, false);
        report.addView(reportHint);

        report.addView(fieldLabel("Desde"));
        reportStartButton = dateButton(reportStart);
        report.addView(reportStartButton, fieldParams());
        report.addView(fieldLabel("Hasta"));
        reportEndButton = dateButton(reportEnd);
        report.addView(reportEndButton, fieldParams());

        Button pdfButton = button("Generar PDF y compartir");
        pdfButton.setOnClickListener(view -> generateAndSharePdf());
        report.addView(pdfButton, fieldParams());

        LinearLayout addTrip = section(content, "Nuevo pasaje");
        addTrip.addView(fieldLabel("Fecha"));
        tripDateButton = dateButton(tripDate);
        addTrip.addView(tripDateButton, fieldParams());

        EditText placeInput = input("Lugar");
        addTrip.addView(fieldLabel("Lugar"));
        addTrip.addView(placeInput, fieldParams());

        EditText amountInput = input("Valor en pesos");
        amountInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        addTrip.addView(fieldLabel("Valor"));
        addTrip.addView(amountInput, fieldParams());

        EditText descriptionInput = input("Descripción del trayecto o motivo");
        addTrip.addView(fieldLabel("Descripción"));
        addTrip.addView(descriptionInput, fieldParams());

        Button addButton = button("Guardar pasaje");
        addButton.setOnClickListener(view -> {
            String place = placeInput.getText().toString().trim();
            String amountText = amountInput.getText().toString().trim();
            String description = descriptionInput.getText().toString().trim();
            if (place.isEmpty()) {
                placeInput.setError("Ingresa el lugar");
                return;
            }
            Long amount = parseAmount(amountText);
            if (amount == null) {
                amountInput.setError("Ingresa un valor válido");
                return;
            }
            if (description.isEmpty()) {
                descriptionInput.setError("Ingresa una descripción");
                return;
            }
            try {
                database.addTrip(tripDate, place, amount, description);
                placeInput.setText("");
                amountInput.setText("");
                descriptionInput.setText("");
                refreshTrips();
                toast("Pasaje guardado.");
            } catch (RuntimeException error) {
                toast("No se pudo guardar el pasaje: " + error.getMessage());
            }
        });
        addTrip.addView(addButton, fieldParams());

        setContentView(scroll);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    NOTIFICATION_PERMISSION_REQUEST);
        }
    }

    private LinearLayout section(LinearLayout parent, String heading) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        android.graphics.drawable.GradientDrawable background =
                new android.graphics.drawable.GradientDrawable();
        background.setColor(0xFFFFFFFF);
        background.setCornerRadius(dp(14));
        card.setBackground(background);
        card.setElevation(dp(2));
        LinearLayout.LayoutParams cardParams = params(ViewGroup.LayoutParams.MATCH_PARENT, -2);
        cardParams.topMargin = dp(18);
        parent.addView(card, cardParams);

        TextView headingView = text(heading, 18, INK, true);
        card.addView(headingView, params(-1, -2));
        return card;
    }

    private TextView fieldLabel(String value) {
        TextView label = text(value, 13, MUTED, true);
        LinearLayout.LayoutParams labelParams = params(-1, -2);
        labelParams.topMargin = dp(11);
        return label;
    }

    private EditText input(String hint) {
        EditText editText = new EditText(this);
        editText.setSingleLine(true);
        editText.setTextSize(15);
        editText.setTextColor(INK);
        editText.setHint(hint);
        editText.setPadding(dp(12), dp(8), dp(12), dp(8));
        return editText;
    }

    private Button dateButton(String date) {
        Button button = button(displayDate(date));
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setOnClickListener(view -> showDatePicker(button, dateForButton(button)));
        return button;
    }

    private String dateForButton(Button button) {
        if (button == advanceDateButton) return advanceDate;
        if (button == tripDateButton) return tripDate;
        if (button == reportStartButton) return reportStart;
        if (button == reportEndButton) return reportEnd;
        return LocalDate.now().format(ISO_DATE);
    }

    private void showDatePicker(Button button, String currentDate) {
        LocalDate date = LocalDate.parse(currentDate, ISO_DATE);
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    String selected = LocalDate.of(year, month + 1, dayOfMonth).format(ISO_DATE);
                    button.setText(displayDate(selected));
                    if (button == advanceDateButton) advanceDate = selected;
                    else if (button == tripDateButton) tripDate = selected;
                    else if (button == reportStartButton) reportStart = selected;
                    else if (button == reportEndButton) reportEnd = selected;
                }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
        picker.show();
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTextColor(ACCENT);
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams layoutParams = params(-1, -2);
        layoutParams.topMargin = dp(4);
        return layoutParams;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void loadProfile() {
        try {
            TravelDatabase.Profile profile = database.getProfile();
            employeeInput.setText(profile.employee);
            advanceToggle.setChecked(profile.hasAdvance);
            advanceInput.setText(profile.hasAdvance ? String.valueOf(profile.advanceAmount) : "");
            advanceDate = profile.advanceDate.isEmpty()
                    ? LocalDate.now().format(ISO_DATE) : profile.advanceDate;
            advanceDateButton.setText(displayDate(advanceDate));
            advanceFields.setVisibility(profile.hasAdvance ? View.VISIBLE : View.GONE);
        } catch (RuntimeException error) {
            toast("No se pudieron leer los datos guardados: " + error.getMessage());
        }
    }

    private boolean saveProfile(boolean showMessage) {
        String employee = employeeInput.getText().toString().trim();
        boolean hasAdvance = advanceToggle.isChecked();
        Long advance = hasAdvance ? parseAmount(advanceInput.getText().toString().trim()) : 0L;
        if (employee.isEmpty()) {
            employeeInput.setError("Ingresa el nombre del empleado");
            return false;
        }
        if (hasAdvance && advance == null) {
            advanceInput.setError("Ingresa un anticipo válido");
            return false;
        }
        try {
            database.saveProfile(employee, advance, hasAdvance ? advanceDate : "", hasAdvance);
            if (showMessage) toast("Datos guardados.");
            return true;
        } catch (RuntimeException error) {
            toast("No se pudieron guardar los datos: " + error.getMessage());
            return false;
        }
    }

    private void refreshTrips() {
        tripsList.removeAllViews();
        List<TravelDatabase.Trip> trips;
        try {
            trips = database.getTrips();
        } catch (RuntimeException error) {
            tripsList.addView(text("No se pudieron cargar los pasajes: " + error.getMessage(), 14, MUTED, false));
            return;
        }
        long total = 0;
        for (TravelDatabase.Trip trip : trips) total += trip.amount;
        tripsSummary.setText(trips.size() + (trips.size() == 1 ? " pasaje" : " pasajes")
                + "  ·  Total acumulado: " + formatAmount(total));
        tripsSummary.setPadding(0, dp(8), 0, dp(4));
        if (trips.isEmpty()) {
            TextView empty = text("Todavía no hay pasajes guardados.", 14, MUTED, false);
            empty.setPadding(0, dp(10), 0, 0);
            tripsList.addView(empty);
            return;
        }
        for (TravelDatabase.Trip trip : trips) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(8), dp(8));
            row.setBackground(roundedBackground(0xFFF4F8F9, 10));
            LinearLayout.LayoutParams rowParams = params(-1, -2);
            rowParams.topMargin = dp(8);
            tripsList.addView(row, rowParams);

            LinearLayout details = new LinearLayout(this);
            details.setOrientation(LinearLayout.VERTICAL);
            row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
            details.addView(text(displayDate(trip.date), 12, ACCENT, true));
            TextView place = text(trip.place, 15, INK, true);
            place.setPadding(0, dp(2), 0, 0);
            details.addView(place);
            TextView description = text(trip.description, 13, MUTED, false);
            description.setPadding(0, dp(2), 0, 0);
            details.addView(description);

            LinearLayout amountAndAction = new LinearLayout(this);
            amountAndAction.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            amountAndAction.setOrientation(LinearLayout.VERTICAL);
            row.addView(amountAndAction, params(-2, -2));
            amountAndAction.addView(text(formatAmount(trip.amount), 14, INK, true));
            Button delete = button("Eliminar");
            delete.setTextSize(12);
            delete.setOnClickListener(view -> confirmDelete(trip));
            amountAndAction.addView(delete);
        }
    }

    private android.graphics.drawable.GradientDrawable roundedBackground(int color, int radiusDp) {
        android.graphics.drawable.GradientDrawable background =
                new android.graphics.drawable.GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radiusDp));
        return background;
    }

    private void confirmDelete(TravelDatabase.Trip trip) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar pasaje")
                .setMessage("¿Quieres eliminar el pasaje de " + trip.place + "?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    try {
                        database.deleteTrip(trip.id);
                        refreshTrips();
                        toast("Pasaje eliminado.");
                    } catch (RuntimeException error) {
                        toast("No se pudo eliminar: " + error.getMessage());
                    }
                })
                .show();
    }

    private void generateAndSharePdf() {
        if (!saveProfile(false)) return;
        LocalDate start = LocalDate.parse(reportStart, ISO_DATE);
        LocalDate end = LocalDate.parse(reportEnd, ISO_DATE);
        if (end.isBefore(start)) {
            toast("La fecha final debe ser igual o posterior a la fecha inicial.");
            return;
        }

        List<TravelDatabase.Trip> trips;
        try {
            trips = database.getTrips(reportStart, reportEnd);
        } catch (RuntimeException error) {
            toast("No se pudieron consultar los pasajes: " + error.getMessage());
            return;
        }
        if (trips.isEmpty()) {
            toast("No hay pasajes en el período seleccionado.");
            return;
        }

        try {
            Uri pdfUri = savePdf(trips);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("application/pdf");
            share.putExtra(Intent.EXTRA_STREAM, pdfUri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Compartir legalización"));
        } catch (IOException | SecurityException | ArithmeticException error) {
            toast("No se pudo generar o compartir el PDF: " + error.getMessage());
        }
    }

    private Uri savePdf(List<TravelDatabase.Trip> trips) throws IOException {
        TravelDatabase.Profile profile = database.getProfile();
        long total = 0;
        for (TravelDatabase.Trip trip : trips) total = Math.addExact(total, trip.amount);
        long balance = Math.subtractExact(profile.advanceAmount, total);

        PdfDocument document = new PdfDocument();
        try {
            renderReport(document, trips, profile, reportEnd, total, balance);
            String fileName = "Legalizacion_pasajes_"
                    + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                    + "_" + System.currentTimeMillis() % 100000 + ".pdf";
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
            values.put(MediaStore.Downloads.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/Legalizacion de pasajes");
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("Android no creó el archivo.");

            try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) throw new IOException("No se pudo abrir el archivo PDF.");
                document.writeTo(output);
            } catch (IOException error) {
                getContentResolver().delete(uri, null, null);
                throw error;
            }
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.Downloads.IS_PENDING, 0);
            if (getContentResolver().update(uri, ready, null, null) != 1) {
                getContentResolver().delete(uri, null, null);
                throw new IOException("No se pudo guardar el archivo en Descargas.");
            }
            return uri;
        } finally {
            document.close();
        }
    }

    private void renderReport(PdfDocument document, List<TravelDatabase.Trip> trips,
                              TravelDatabase.Profile profile, String legalizationDate,
                              long total, long balance) {
        Paint regular = new Paint(Paint.ANTI_ALIAS_FLAG);
        regular.setColor(0xFF000000);
        regular.setTypeface(Typeface.create("Arial", Typeface.NORMAL));
        regular.setTextSize(10);
        Paint bold = new Paint(regular);
        bold.setTypeface(Typeface.create("Arial", Typeface.BOLD));
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(0xFF000000);
        line.setStrokeWidth(0.6f);
        line.setStyle(Paint.Style.STROKE);
        Paint headerFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        headerFill.setColor(0xFFD8D8D8);

        float left = 28;
        float top = 34;
        float titleHeight = 41.25f;
        float dataRowHeight = 38.25f;
        float tableHeaderHeight = 16f;
        float tableTop = top + titleHeight + 5 * 15f + 12.75f;
        float endY = tableTop + tableHeaderHeight
                + trips.size() * dataRowHeight + dataRowHeight;
        float scale = Math.min(1f, (PAGE_HEIGHT - top - 28f) / (endY - top));

        PdfDocument.Page page = newPage(document, 1);
        Canvas canvas = page.getCanvas();
        canvas.save();
        canvas.translate((PAGE_WIDTH * (1f - scale)) / 2f, (PAGE_HEIGHT * (1f - scale)) / 2f);
        canvas.scale(scale, scale);

        Bitmap logo = BitmapFactory.decodeResource(getResources(), R.drawable.excel_logo);
        float logoWidth = 138f;
        if (logo != null) {
            float logoHeight = logoWidth * logo.getHeight() / logo.getWidth();
            canvas.drawBitmap(logo, null,
                    new android.graphics.RectF(left, top + (titleHeight - logoHeight) / 2,
                            left + logoWidth, top + (titleHeight + logoHeight) / 2), regular);
        }

        Paint title = new Paint(bold);
        title.setTextSize(18);
        title.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("LEGALIZACION DE TRANSPORTES", left + logoWidth + 8,
                top + 28, title);

        float y = top + titleHeight;
        drawHeaderRow(canvas, left, y, 15, line);
        drawHeaderField(canvas, "Fecha de legalización:", displayExcelDate(legalizationDate),
                left, left + 126, y + 10, regular, bold);
        drawHeaderField(canvas, "Fecha anticipo dinero:",
                profile.hasAdvance ? displayExcelDate(profile.advanceDate) : "",
                343, 475, y + 10, regular, bold);
        y += 15;
        drawHeaderRow(canvas, left, y, 15, line);
        drawHeaderField(canvas, "Nombre empleado:", profile.employee,
                left, left + 126, y + 10, regular, bold);
        y += 15;
        drawHeaderRow(canvas, left, y, 15, line);
        drawHeaderField(canvas, "Valor del anticipo:",
                profile.hasAdvance ? formatExcelMoney(profile.advanceAmount) : "",
                left, left + 126, y + 10, regular, bold);
        y += 15;
        drawHeaderRow(canvas, left, y, 15, line);
        drawHeaderField(canvas, "Valor total de transporte:", formatExcelMoney(total),
                left, left + 126, y + 10, regular, bold);
        y += 15;
        drawHeaderRow(canvas, left, y, 15, line);
        drawHeaderField(canvas, "Saldo pendiente:", formatExcelMoney(balance),
                left, left + 126, y + 10, regular, bold);
        y += 15 + 12.75f;

        float[] widths = {97f, 108f, 89f, 261f};
        String[] columnLabels = {"Fecha", "Lugar", "Valor", "Descripción"};
        float x = left;
        for (int column = 0; column < widths.length; column++) {
            canvas.drawRect(x, y, x + widths[column], y + tableHeaderHeight, headerFill);
            canvas.drawRect(x, y, x + widths[column], y + tableHeaderHeight, line);
            canvas.drawText(columnLabels[column], x + 5, y + 11.5f, bold);
            x += widths[column];
        }
        y += tableHeaderHeight;

        for (TravelDatabase.Trip trip : trips) {
            String[] values = {
                    displayExcelDate(trip.date),
                    trip.place,
                    formatExcelTableValue(trip.amount),
                    trip.description
            };
            x = left;
            for (int column = 0; column < widths.length; column++) {
                canvas.drawRect(x, y, x + widths[column], y + dataRowHeight, line);
                if (column == 0 || column == 2) {
                    regular.setTextAlign(Paint.Align.RIGHT);
                    canvas.drawText(values[column], x + widths[column] - 5,
                            centeredBaseline(y, dataRowHeight, regular), regular);
                    regular.setTextAlign(Paint.Align.LEFT);
                } else {
                    drawWrappedCell(canvas, values[column], x + 5, y,
                            widths[column] - 10, dataRowHeight, regular);
                }
                x += widths[column];
            }
            y += dataRowHeight;
        }

        float totalLeftWidth = widths[0] + widths[1];
        canvas.drawRect(left, y, left + totalLeftWidth, y + dataRowHeight, line);
        canvas.drawRect(left + totalLeftWidth, y, left + totalLeftWidth + widths[2],
                y + dataRowHeight, line);
        canvas.drawRect(left + totalLeftWidth + widths[2], y,
                left + totalLeftWidth + widths[2] + widths[3], y + dataRowHeight, line);
        canvas.drawText("TOTAL", left + 5, y + 22, bold);
        bold.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(formatExcelTableValue(total),
                left + totalLeftWidth + widths[2] - 5, y + 22, bold);
        bold.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("Firma de quien autoriza:",
                left + totalLeftWidth + widths[2] + 5, y + 22, bold);

        canvas.restore();
        document.finishPage(page);
    }

    private PdfDocument.Page newPage(PdfDocument document, int number) {
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(
                PAGE_WIDTH, PAGE_HEIGHT, number).create();
        return document.startPage(pageInfo);
    }

    private void drawHeaderField(Canvas canvas, String label, String value, float labelX,
                                 float valueX, float baseline, Paint regular, Paint bold) {
        canvas.drawText(label, labelX, baseline, bold);
        canvas.drawText(value, valueX, baseline, regular);
    }

    private void drawHeaderRow(Canvas canvas, float left, float y, float height, Paint line) {
        float right = 584f;
        canvas.drawRect(left, y, right, y + height, line);
        canvas.drawLine(left + 126f, y, left + 126f, y + height, line);
        canvas.drawLine(left + 315f, y, left + 315f, y + height, line);
        canvas.drawLine(left + 447f, y, left + 447f, y + height, line);
    }

    private void drawWrappedCell(Canvas canvas, String value, float x, float top,
                                 float maxWidth, float maxHeight, Paint paint) {
        List<String> lines = wrap(value, paint, maxWidth);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        float lineHeight = 12;
        int maxLines = Math.max(1, (int) (maxHeight / lineHeight));
        int visibleLines = Math.min(lines.size(), maxLines);
        float textHeight = (visibleLines - 1) * lineHeight;
        float baseline = top + (maxHeight - textHeight) / 2
                - (metrics.ascent + metrics.descent) / 2;
        canvas.save();
        canvas.clipRect(x - 1, top, x + maxWidth + 1, top + maxHeight);
        for (int index = 0; index < visibleLines; index++) {
            canvas.drawText(lines.get(index), x, baseline + index * lineHeight, paint);
        }
        canvas.restore();
    }

    private float centeredBaseline(float top, float height, Paint paint) {
        Paint.FontMetrics metrics = paint.getFontMetrics();
        return top + height / 2 - (metrics.ascent + metrics.descent) / 2;
    }

    private List<String> wrap(String value, Paint paint, float maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : value.split("\\s+")) {
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (current.length() > 0 && paint.measureText(candidate) > maxWidth) {
                lines.add(current.toString());
                current = new StringBuilder(word);
            } else {
                current = new StringBuilder(candidate);
            }
        }
        if (current.length() > 0) lines.add(current.toString());
        if (lines.isEmpty()) lines.add("");
        return lines;
    }

    private Long parseAmount(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        try {
            long amount = Long.parseLong(value.trim());
            return amount < 0 ? null : amount;
        } catch (NumberFormatException error) {
            return null;
        }
    }

    private String formatAmount(long amount) {
        return "$ " + String.format(Locale.US, "%,d", amount).replace(',', '.');
    }

    private String formatExcelMoney(long amount) {
        return "$" + String.format(Locale.US, "%,d", amount).replace(',', '.');
    }

    private String formatExcelTableValue(long amount) {
        return String.format(Locale.US, "%,d", amount).replace(',', '.') + ",00";
    }

    private String displayDate(String isoDate) {
        return LocalDate.parse(isoDate, ISO_DATE).format(DISPLAY_DATE);
    }

    private String displayExcelDate(String isoDate) {
        return LocalDate.parse(isoDate, ISO_DATE)
                .format(DateTimeFormatter.ofPattern("d/M/yyyy", new Locale("es", "CO")));
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
