package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.List;

/** The server's answer to a preview, an apply or an action. */
public record EditorReview(
        boolean valid,
        boolean applied,
        List<String> lines) {
    public List<String> encode() {
        List<String> encoded = new ArrayList<>();
        encoded.add(Boolean.toString(valid));
        encoded.add(Boolean.toString(applied));
        encoded.addAll(lines);
        return encoded;
    }

    public static EditorReview decode(List<String> encoded) {
        return new EditorReview(
                Boolean.parseBoolean(encoded.get(0)),
                Boolean.parseBoolean(encoded.get(1)),
                List.copyOf(encoded.subList(2, encoded.size())));
    }
}
