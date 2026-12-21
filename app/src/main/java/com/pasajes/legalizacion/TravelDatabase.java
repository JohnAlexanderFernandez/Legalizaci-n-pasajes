package com.pasajes.legalizacion;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

final class TravelDatabase extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "legalizacion_pasajes.db";
    private static final int DATABASE_VERSION = 2;

    TravelDatabase(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE profile (id INTEGER PRIMARY KEY CHECK(id = 1), "
                + "employee TEXT NOT NULL DEFAULT '', advance_amount INTEGER NOT NULL DEFAULT 0, "
                + "advance_date TEXT NOT NULL, has_advance INTEGER NOT NULL DEFAULT 0)");
        database.execSQL("INSERT INTO profile (id, advance_date, has_advance) VALUES (1, '', 0)");
        database.execSQL("CREATE TABLE trips (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "trip_date TEXT NOT NULL, place TEXT NOT NULL, amount INTEGER NOT NULL, "
                + "description TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            database.execSQL("ALTER TABLE profile ADD COLUMN has_advance INTEGER NOT NULL DEFAULT 0");
            database.execSQL("UPDATE profile SET has_advance = 1 WHERE advance_amount > 0");
        }
    }

    Profile getProfile() {
        SQLiteDatabase database = getReadableDatabase();
        try (Cursor cursor = database.rawQuery(
                "SELECT employee, advance_amount, advance_date, has_advance "
                        + "FROM profile WHERE id = 1", null)) {
            if (cursor.moveToFirst()) {
                return new Profile(cursor.getString(0), cursor.getLong(1), cursor.getString(2),
                        cursor.getInt(3) != 0);
            }
        }
        throw new IllegalStateException("No se encontró el perfil local.");
    }

    void saveProfile(String employee, long advanceAmount, String advanceDate, boolean hasAdvance) {
        ContentValues values = new ContentValues();
        values.put("employee", employee);
        values.put("advance_amount", advanceAmount);
        values.put("advance_date", advanceDate);
        values.put("has_advance", hasAdvance ? 1 : 0);
        int updated = getWritableDatabase().update("profile", values, "id = 1", null);
        if (updated != 1) {
            throw new IllegalStateException("No se pudo guardar el perfil.");
        }
    }

    long addTrip(String date, String place, long amount, String description) {
        ContentValues values = new ContentValues();
        values.put("trip_date", date);
        values.put("place", place);
        values.put("amount", amount);
        values.put("description", description);
        return getWritableDatabase().insertOrThrow("trips", null, values);
    }

    List<Trip> getTrips() {
        List<Trip> trips = new ArrayList<>();
        SQLiteDatabase database = getReadableDatabase();
        try (Cursor cursor = database.rawQuery(
                "SELECT id, trip_date, place, amount, description FROM trips "
                        + "ORDER BY trip_date DESC, id DESC", null)) {
            while (cursor.moveToNext()) {
                trips.add(new Trip(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getLong(3), cursor.getString(4)));
            }
        }
        return trips;
    }

    List<Trip> getTrips(String startDate, String endDate) {
        List<Trip> trips = new ArrayList<>();
        SQLiteDatabase database = getReadableDatabase();
        try (Cursor cursor = database.rawQuery(
                "SELECT id, trip_date, place, amount, description FROM trips "
                        + "WHERE trip_date >= ? AND trip_date <= ? ORDER BY trip_date, id",
                new String[]{startDate, endDate})) {
            while (cursor.moveToNext()) {
                trips.add(new Trip(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getLong(3), cursor.getString(4)));
            }
        }
        return trips;
    }

    void deleteTrip(long id) {
        int deleted = getWritableDatabase().delete("trips", "id = ?", new String[]{String.valueOf(id)});
        if (deleted != 1) {
            throw new IllegalStateException("No se pudo eliminar el pasaje.");
        }
    }

    static final class Profile {
        final String employee;
        final long advanceAmount;
        final String advanceDate;
        final boolean hasAdvance;

        Profile(String employee, long advanceAmount, String advanceDate, boolean hasAdvance) {
            this.employee = employee;
            this.advanceAmount = advanceAmount;
            this.advanceDate = advanceDate;
            this.hasAdvance = hasAdvance;
        }
    }

    static final class Trip {
        final long id;
        final String date;
        final String place;
        final long amount;
        final String description;

        Trip(long id, String date, String place, long amount, String description) {
            this.id = id;
            this.date = date;
            this.place = place;
            this.amount = amount;
            this.description = description;
        }
    }
}
