package com.dodibo.learncore.elearningcore.question.importer;

import java.util.Collections;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One question row: trimmed, non-blank cells by canonical column name.
 */
record QuestionCsvRow(int number, Map<String, String> cells, boolean hasExtraCells) {

    /** The cell value, or null when it is blank or its column is absent. */
    String get(String column) {
        return cells.get(column);
    }

    boolean has(String column) {
        return cells.containsKey(column);
    }

    /** Numbers N of the filled columns matching a pattern whose first group is N, e.g. option_(\d+). */
    SortedSet<Integer> numbersOf(Pattern columnPattern) {
        SortedSet<Integer> numbers = new TreeSet<>();
        for (String column : cells.keySet()) {
            Matcher matcher = columnPattern.matcher(column);
            if (matcher.matches()) {
                numbers.add(Integer.parseInt(matcher.group(1)));
            }
        }
        return Collections.unmodifiableSortedSet(numbers);
    }
}
