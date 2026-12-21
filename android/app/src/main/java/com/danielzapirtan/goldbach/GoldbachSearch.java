package com.danielzapirtan.goldbach;

import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicBoolean;

final class GoldbachSearch {
    private static final BigInteger TWO = BigInteger.valueOf(2);
    private static final BigInteger THREE = BigInteger.valueOf(3);
    private static final BigInteger[] SMALL_PRIMES = {
            TWO, THREE, BigInteger.valueOf(5), BigInteger.valueOf(7),
            BigInteger.valueOf(11), BigInteger.valueOf(13), BigInteger.valueOf(17),
            BigInteger.valueOf(19), BigInteger.valueOf(23), BigInteger.valueOf(29),
            BigInteger.valueOf(31), BigInteger.valueOf(37)
    };
    private static final int[] WHEEL_STEPS = {2, 4, 2, 4, 6, 2, 6, 4};

    private GoldbachSearch() {}

    static Partition findPartition(
            BigInteger number,
            BigInteger startCandidate,
            AtomicBoolean pauseRequested,
            ProgressListener progressListener
    ) {
        BigInteger limit = number.divide(TWO);
        BigInteger candidate = startCandidate;
        BigInteger checked = BigInteger.ZERO;
        int candidatesSinceProgress = 0;

        while (candidate.compareTo(limit) <= 0) {
            checkPause(pauseRequested, candidate);
            try {
                if (isPrime(candidate, pauseRequested)) {
                    BigInteger other = number.subtract(candidate);
                    if (isPrime(other, pauseRequested)) {
                        return new Partition(candidate, other);
                    }
                }
            } catch (SearchPausedException exception) {
                throw new SearchPausedException(candidate);
            }

            candidate = candidate.add(TWO);
            checked = checked.add(BigInteger.ONE);
            candidatesSinceProgress++;
            if (candidatesSinceProgress == 64) {
                progressListener.onProgress(candidate, checked);
                candidatesSinceProgress = 0;
            }
        }
        return null;
    }

    private static boolean isPrime(BigInteger number, AtomicBoolean pauseRequested) {
        if (number.compareTo(TWO) < 0) {
            return false;
        }
        for (BigInteger prime : SMALL_PRIMES) {
            if (number.equals(prime)) {
                return true;
            }
            if (number.mod(prime).signum() == 0) {
                return false;
            }
        }

        BigInteger divisor = BigInteger.valueOf(41);
        BigInteger divisorSquared = divisor.multiply(divisor);
        int stepIndex = 0;
        int divisions = 0;
        while (divisorSquared.compareTo(number) <= 0) {
            if (number.mod(divisor).signum() == 0) {
                return false;
            }
            divisor = divisor.add(BigInteger.valueOf(WHEEL_STEPS[stepIndex]));
            divisorSquared = divisor.multiply(divisor);
            stepIndex = (stepIndex + 1) % WHEEL_STEPS.length;
            divisions++;
            if (divisions % 2048 == 0) {
                checkPause(pauseRequested, null);
            }
        }
        return true;
    }

    private static void checkPause(AtomicBoolean pauseRequested, BigInteger candidate) {
        if (pauseRequested.get() || Thread.currentThread().isInterrupted()) {
            throw new SearchPausedException(candidate);
        }
    }

    interface ProgressListener {
        void onProgress(BigInteger nextCandidate, BigInteger checked);
    }

    static final class Partition {
        final BigInteger left;
        final BigInteger right;

        Partition(BigInteger left, BigInteger right) {
            this.left = left;
            this.right = right;
        }
    }

    static final class SearchPausedException extends RuntimeException {
        final BigInteger candidate;

        SearchPausedException(BigInteger candidate) {
            this.candidate = candidate;
        }
    }
}
