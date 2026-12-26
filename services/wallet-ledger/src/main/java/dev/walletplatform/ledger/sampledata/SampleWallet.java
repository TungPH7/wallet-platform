package dev.walletplatform.ledger.sampledata;

/**
 * A wallet of the sample data file. The opening balance is in the smallest unit of the currency.
 */
record SampleWallet(
    String tenantId, String ownerSubject, String walletNumber, long openingBalance) {}
