package dev.walletplatform.support.errors;

/**
 * One entry of the error catalog.
 *
 * @param status the HTTP status, from 400 to 599
 */
public record ErrorEntry(String code, int status, String vietnamese, String english) {}
