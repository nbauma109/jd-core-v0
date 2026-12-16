package jd.core.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@SuppressWarnings("all") public class LoopVariablesOfTheSameNameAndType {
    static class Builder {
        int width;
        boolean scalable;

        Builder width(int width) {
            this.width = width;
            return this;
        }
    }

    static Builder builder() {
        return new Builder();
    }

    /** Variables of the same name and type, in three loops: the first loop ends with a loop which has no body of its own. */
    static List<Integer> adjust(List<String> headers, List<List<String>> rows) {
        final List<Builder> builders = new ArrayList<>();
        for (int i = 0; i < headers.size(); i++) {
            final String header = headers.get(i);
            final Builder builder = builder().width(header.length());
            builders.add(builder);
            for (final List<String> row : rows) {
                final String cell = row.get(i);
                if (cell.length() > builder.width) {
                    builder.width(cell.length());
                }
            }
        }
        int total = 0;
        for (final Builder builder : builders) {
            if (builder.scalable) {
                total += builder.width;
            }
        }
        for (int i = 0; i < builders.size(); i++) {
            final Builder builder = builders.get(i);
            if (builder.scalable) {
                builders.set(i, builder().width(builder.width / 2));
            }
        }
        final List<Integer> widths = new ArrayList<>();
        builders.forEach(builder -> widths.add(builder.width));
        return widths;
    }
}
