package com.danielzapirtan.goldbach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;

import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;

public final class GoldbachSearchTest {
    @Test
    public void findsSmallestPartitionForSix() {
        GoldbachSearch.Partition result = find("6");

        assertNotNull(result);
        assertEquals(new BigInteger("3"), result.left);
        assertEquals(new BigInteger("3"), result.right);
    }

    @Test
    public void findsSmallestPartitionForOneHundred() {
        GoldbachSearch.Partition result = find("100");

        assertNotNull(result);
        assertEquals(new BigInteger("3"), result.left);
        assertEquals(new BigInteger("97"), result.right);
    }

    @Test
    public void pausesAtTheCurrentCandidate() {
        AtomicBoolean pauseRequested = new AtomicBoolean(true);

        GoldbachSearch.SearchPausedException exception = assertThrows(
                GoldbachSearch.SearchPausedException.class,
                () -> GoldbachSearch.findPartition(
                        new BigInteger("100"),
                        new BigInteger("3"),
                        pauseRequested,
                        (candidate, checked) -> {}));

        assertEquals(new BigInteger("3"), exception.candidate);
    }

    private GoldbachSearch.Partition find(String number) {
        return GoldbachSearch.findPartition(
                new BigInteger(number),
                new BigInteger("3"),
                new AtomicBoolean(false),
                (candidate, checked) -> {});
    }
}
