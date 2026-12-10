package com.ajaib.api.listeners;

import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

/**
 * Retries failed live API tests up to {@link #MAX_RETRY_COUNT} times immediately,
 * with zero explicit waits or sleep calls.
 */
public class RetryAnalyzer implements IRetryAnalyzer {

    public static final int MAX_RETRY_COUNT = 3;

    private int retryCount = 0;

    @Override
    public boolean retry(ITestResult result) {
        if (retryCount < MAX_RETRY_COUNT) {
            retryCount++;
            return true;
        }
        return false;
    }

    public int getRetryCount() {
        return retryCount;
    }
}
