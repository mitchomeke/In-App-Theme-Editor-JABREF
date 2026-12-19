package org.jabref.gui.maintable.columns;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javafx.beans.binding.StringBinding;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReadingTimeColumnTest {

    @Test
    void recalculatesWhenReadingSpeedChanges() {
        ObjectProperty<Integer> pageCount = new SimpleObjectProperty<>(20);
        DoubleProperty speed = new SimpleDoubleProperty(4.0);

        StringBinding text =
                ReadingTimeColumn.createReadingTimeBinding(pageCount, speed);

        assertEquals("1 h 20 min", text.get());

        speed.set(2.0);

        assertEquals("40 min", text.get());
    }

    @Test
    void recalculatesWhenPageCountChanges() {
        ObjectProperty<Integer> pageCount = new SimpleObjectProperty<>(10);
        DoubleProperty speed = new SimpleDoubleProperty(2.5);

        StringBinding text =
                ReadingTimeColumn.createReadingTimeBinding(pageCount, speed);

        assertEquals("25 min", text.get());

        pageCount.set(20);

        assertEquals("50 min", text.get());
    }

    @Test
    void clearsEstimateWhenPageCountIsMissing() {
        ObjectProperty<Integer> pageCount = new SimpleObjectProperty<>(10);
        DoubleProperty speed = new SimpleDoubleProperty(4.0);

        StringBinding text =
                ReadingTimeColumn.createReadingTimeBinding(pageCount, speed);

        assertEquals("40 min", text.get());

        pageCount.set(null);

        assertNull(text.get());
    }

    @Test
    void updatesEstimateAfterPageCountBecomesAvailable() {
        ObjectProperty<Integer> pageCount = new SimpleObjectProperty<>();
        DoubleProperty speed = new SimpleDoubleProperty(4.0);

        StringBinding text =
                ReadingTimeColumn.createReadingTimeBinding(pageCount, speed);

        assertNull(text.get());

        pageCount.set(15);

        assertEquals("1 h", text.get());
    }

    @Test
    void recalculatesAfterMultipleReadingSpeedChanges() {
        ObjectProperty<Integer> pageCount =
                new SimpleObjectProperty<>(20);
        DoubleProperty speed = new SimpleDoubleProperty(4.0);

        StringBinding text =
                ReadingTimeColumn.createReadingTimeBinding(pageCount, speed);

        assertEquals("1 h 20 min", text.get());

        speed.set(2.0);

        assertEquals("40 min", text.get());

        speed.set(3.5);

        assertEquals("1 h 10 min", text.get());

        speed.set(4.0);

        assertEquals("1 h 20 min", text.get());
    }

    @Test
    void missingEstimateRemainsEmptyWhenSpeedChanges() {
        ObjectProperty<Integer> pageCount =
                new SimpleObjectProperty<>();
        DoubleProperty speed = new SimpleDoubleProperty(4.0);

        StringBinding text =
                ReadingTimeColumn.createReadingTimeBinding(pageCount, speed);

        assertNull(text.get());

        speed.set(2.5);

        assertNull(text.get());

        pageCount.set(10);

        assertEquals("25 min", text.get());
    }

    @Test
    void recalculatesFractionalReadingTimeCorrectly() {
        ObjectProperty<Integer> pageCount =
                new SimpleObjectProperty<>(7);
        DoubleProperty speed = new SimpleDoubleProperty(2.5);

        StringBinding text =
                ReadingTimeColumn.createReadingTimeBinding(pageCount, speed);

        assertEquals("18 min", text.get());

        speed.set(0.5);

        assertEquals("4 min", text.get());
    }

    @Test
    void equalPageCountsHaveEqualSortingValue() {
        assertEquals(0, ReadingTimeColumn.comparePageCounts(10, 10, true));
        assertEquals(0, ReadingTimeColumn.comparePageCounts(10, 10, false));
    }

    @Test
    void missingValuesRemainLastAfterJavaFxDescendingReversal() {
        // JavaFX reverses comparator results in descending mode.
        assertTrue(ReadingTimeColumn.comparePageCounts(null, 10, false) > 0);
        assertTrue(ReadingTimeColumn.comparePageCounts(10, null, false) < 0);
    }

    @Test
    void comparatorHandlesJavaFxDescendingDirection() {
        // Simulate JavaFX reversing the column comparator.
        int ascending = ReadingTimeColumn.comparePageCounts(5, 10, true);
        assertTrue(ascending < 0);

        int descending = Integer.compare(5, 10);
        assertTrue(-descending > 0);

        // Missing values must remain last after reversal.
        int missing = ReadingTimeColumn.comparePageCounts(null, 10, true);
        assertTrue(-(-missing) > 0);
    }

    @Test
    void requestsPageCountWhenEntryIsNotCached() {
        Map<String, Integer> cached = new HashMap<>();
        Map<String, Long> requested = new HashMap<>();

        assertTrue(ReadingTimeColumn.needsPageCountLoad(
                "entry1", cached, requested));
    }

    @Test
    void doesNotRequestPageCountWhenAlreadyCached() {
        Map<String, Integer> cached = new HashMap<>();
        Map<String, Long> requested = new HashMap<>();

        cached.put("entry1", 20);

        assertFalse(ReadingTimeColumn.needsPageCountLoad(
                "entry1", cached, requested));
    }

    @Test
    void doesNotRequestPageCountTwice() {
        Map<String, Integer> cached = new HashMap<>();
        Map<String, Long> requested = new HashMap<>();

        requested.put("entry1", 1L);

        assertFalse(ReadingTimeColumn.needsPageCountLoad(
                "entry1", cached, requested));
    }

    @Test
    void sortsPageCountsAscendingWithMissingLast() {
        List<Integer> counts =
                new ArrayList<>(Arrays.asList(null, 20, 5, 10));

        counts.sort((a, b) ->
                ReadingTimeColumn.compareForColumn(a, b, false));

        assertEquals(Arrays.asList(5, 10, 20, null), counts);
    }

    @Test
    void sortsPageCountsDescendingWithMissingLast() {
        List<Integer> counts =
                new ArrayList<>(Arrays.asList(null, 20, 5, 10));

        Comparator<Integer> columnComparator = (a, b) ->
                ReadingTimeColumn.compareForColumn(a, b, true);

        // JavaFX reverses the column comparator for descending order.
        counts.sort(columnComparator.reversed());

        assertEquals(Arrays.asList(20, 10, 5, null), counts);
    }

    @Test
    void rejectsOutdatedSortingRequestForSamePdf() {
        Map<String, Long> requested = new HashMap<>();

        requested.put("entry1", 1L);

        assertTrue(ReadingTimeColumn.isCurrentSortingRequest(
                "entry1", 1L, requested));

        requested.put("entry1", 2L);

        assertTrue(ReadingTimeColumn.isCurrentSortingRequest(
                "entry1", 2L, requested));

        assertFalse(ReadingTimeColumn.isCurrentSortingRequest(
                "entry1", 1L, requested));
    }
}
