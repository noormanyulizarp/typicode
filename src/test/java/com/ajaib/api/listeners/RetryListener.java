package com.ajaib.api.listeners;

import com.ajaib.api.config.TestGroups;
import org.testng.IAnnotationTransformer;
import org.testng.IRetryAnalyzer;
import org.testng.annotations.ITestAnnotation;
import org.testng.internal.annotations.DisabledRetryAnalyzer;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * Automatically attaches {@link RetryAnalyzer} to live API regression tests
 * while keeping deterministic offline edge-case tests non-retried.
 */
public class RetryListener implements IAnnotationTransformer {

    @Override
    public void transform(
            ITestAnnotation annotation,
            Class testClass,
            Constructor testConstructor,
            Method testMethod
    ) {
        Class<? extends IRetryAnalyzer> current = annotation.getRetryAnalyzerClass();
        if (current != null && !DisabledRetryAnalyzer.class.equals(current)) {
            return;
        }
        String[] groups = annotation.getGroups();
        if (groups != null && Arrays.asList(groups).contains(TestGroups.REGRESSION)) {
            annotation.setRetryAnalyzer(RetryAnalyzer.class);
        }
    }
}
