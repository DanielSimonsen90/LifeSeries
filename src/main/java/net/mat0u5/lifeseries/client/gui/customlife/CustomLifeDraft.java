package net.mat0u5.lifeseries.client.gui.customlife;

import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileCodec;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The executor's unsaved edits, and the saved revision they are based on. */
final class CustomLifeDraft {
    private final Map<String, String> entries = new TreeMap<>();
    private long revision;
    private boolean changed;

    public void load(long savedRevision, Map<String, String> saved) {
        revision = savedRevision;
        changed = false;
        entries.clear();
        entries.putAll(saved);
    }

    public boolean changed() { return changed; }

    public void markSaved() { changed = false; }

    public long revision() { return revision; }

    public String value(String key) { return entries.get(key); }

    public String plainValue(String key) {
        String encoded = entries.get(key);
        return encoded == null ? "" : CustomLifeProfileCodec.plain(encoded);
    }

    /** A null value returns the entry to its default. */
    public void set(String key, String value) {
        if (value == null) entries.remove(key);
        else entries.put(key, value);
        changed = true;
    }

    public TwistOwnership ownership(String twist) {
        String value = entries.get(CustomLifeProfileCodec.OWNERSHIP_PREFIX + twist);
        return value == null ? TwistOwnership.DISABLED : TwistOwnership.valueOf(value);
    }

    public void setOwnership(String twist, TwistOwnership ownership) {
        String value = ownership == TwistOwnership.DISABLED ? null : ownership.name();
        set(CustomLifeProfileCodec.OWNERSHIP_PREFIX + twist, value);
    }

    /** A preview or apply request body: the base revision followed by the entries. */
    public List<String> request(String type) {
        List<String> request = new ArrayList<>();
        request.add(type);
        request.add(Long.toString(revision));
        entries.forEach((key, value) -> request.add(key + "=" + value));
        return request;
    }
}
