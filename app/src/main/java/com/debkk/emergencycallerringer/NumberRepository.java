package com.debkk.emergencycallerringer;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Persistent storage for the list of monitored emergency numbers.
 *
 * Numbers are stored as a JSON-style pipe-delimited string in SharedPreferences.
 * Each entry is stored in its raw user-entered form (e.g. "+8809638764881").
 * Matching is done via PhoneNumberUtils.isSameNumber() which handles format variants.
 *
 * CRUD operations:
 *  - add(number)       → validates + saves
 *  - update(old, new)  → replaces one entry
 *  - delete(number)    → removes matching entry
 *  - getAll()          → returns ordered list
 *  - isMonitored(num)  → checks incoming against all stored numbers
 *
 * The default number (+8809638764881) is seeded on first launch.
 */
public class NumberRepository {

    private static final String PREFS_NAME   = "emergency_numbers";
    private static final String KEY_NUMBERS  = "numbers";
    private static final String KEY_SEEDED   = "seeded_v1";
    private static final String DELIMITER    = "|";
    private static final String DEFAULT_NUMBER = "+8809638764881";

    private final SharedPreferences prefs;

    public NumberRepository(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        seedDefaultIfNeeded();
    }

    // ──────────────────────────────────────────────
    // Seed
    // ──────────────────────────────────────────────

    private void seedDefaultIfNeeded() {
        if (!prefs.getBoolean(KEY_SEEDED, false)) {
            List<String> list = new ArrayList<>();
            list.add(DEFAULT_NUMBER);
            saveList(list);
            prefs.edit().putBoolean(KEY_SEEDED, true).apply();
        }
    }

    // ──────────────────────────────────────────────
    // Read
    // ──────────────────────────────────────────────

    /**
     * Returns all stored numbers in insertion order, no duplicates.
     */
    public List<String> getAll() {
        String raw = prefs.getString(KEY_NUMBERS, "");
        List<String> result = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return result;
        for (String part : raw.split("\\" + DELIMITER, -1)) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    /**
     * Returns true if the incoming number matches any stored monitored number.
     *
     * @param incomingRaw raw incoming number from TelephonyManager
     */
    public boolean isMonitored(String incomingRaw) {
        if (incomingRaw == null || incomingRaw.trim().isEmpty()) return false;
        for (String stored : getAll()) {
            if (PhoneNumberUtils.isSameNumber(stored, incomingRaw)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Find the stored entry that matches the given number (for display purposes).
     * Returns null if not found.
     */
    public String findMatch(String incomingRaw) {
        for (String stored : getAll()) {
            if (PhoneNumberUtils.isSameNumber(stored, incomingRaw)) {
                return stored;
            }
        }
        return null;
    }

    // ──────────────────────────────────────────────
    // Write
    // ──────────────────────────────────────────────

    /**
     * Add a new number to the list.
     *
     * @param number number to add (any format)
     * @return AddResult indicating success or reason for failure
     */
    public AddResult add(String number) {
        if (number == null || number.trim().isEmpty()) {
            return AddResult.EMPTY;
        }
        String entry = number.trim();
        String normalized = PhoneNumberUtils.normalize(entry);
        if (normalized.length() < 7) {
            return AddResult.TOO_SHORT;
        }
        List<String> list = getAll();
        // Duplicate check
        for (String existing : list) {
            if (PhoneNumberUtils.isSameNumber(existing, entry)) {
                return AddResult.DUPLICATE;
            }
        }
        list.add(entry);
        saveList(list);
        return AddResult.SUCCESS;
    }

    /**
     * Update an existing number. Preserves position in list.
     *
     * @param oldNumber the stored number to replace (exact stored string)
     * @param newNumber new number value
     * @return UpdateResult indicating success or failure reason
     */
    public UpdateResult update(String oldNumber, String newNumber) {
        if (newNumber == null || newNumber.trim().isEmpty()) {
            return UpdateResult.EMPTY;
        }
        String newEntry = newNumber.trim();
        String normalized = PhoneNumberUtils.normalize(newEntry);
        if (normalized.length() < 7) {
            return UpdateResult.TOO_SHORT;
        }
        List<String> list = getAll();
        int idx = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equals(oldNumber)) {
                idx = i;
                break;
            }
        }
        if (idx == -1) {
            return UpdateResult.NOT_FOUND;
        }
        // Check duplicate against other entries
        for (int i = 0; i < list.size(); i++) {
            if (i != idx && PhoneNumberUtils.isSameNumber(list.get(i), newEntry)) {
                return UpdateResult.DUPLICATE;
            }
        }
        list.set(idx, newEntry);
        saveList(list);
        return UpdateResult.SUCCESS;
    }

    /**
     * Delete a number from the list by its exact stored string.
     *
     * @param number exact stored string to remove
     * @return true if removed, false if not found
     */
    public boolean delete(String number) {
        List<String> list = getAll();
        boolean removed = list.remove(number);
        if (removed) saveList(list);
        return removed;
    }

    /**
     * Delete all numbers.
     */
    public void deleteAll() {
        saveList(new ArrayList<>());
    }

    // ──────────────────────────────────────────────
    // Internal
    // ──────────────────────────────────────────────

    private void saveList(List<String> list) {
        // Deduplicate while preserving order
        LinkedHashSet<String> seen = new LinkedHashSet<>(list);
        StringBuilder sb = new StringBuilder();
        for (String s : seen) {
            if (sb.length() > 0) sb.append(DELIMITER);
            sb.append(s);
        }
        prefs.edit().putString(KEY_NUMBERS, sb.toString()).apply();
    }

    // ──────────────────────────────────────────────
    // Result enums
    // ──────────────────────────────────────────────

    public enum AddResult {
        SUCCESS, DUPLICATE, EMPTY, TOO_SHORT
    }

    public enum UpdateResult {
        SUCCESS, DUPLICATE, EMPTY, TOO_SHORT, NOT_FOUND
    }
}
