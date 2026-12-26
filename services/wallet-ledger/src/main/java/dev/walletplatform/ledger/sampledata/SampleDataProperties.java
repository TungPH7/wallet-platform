package dev.walletplatform.ledger.sampledata;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the sample data.
 *
 * @param enabled whether to load any sample data
 * @param tenants ids of the tenants to load from the file
 * @param file path of the sample data file
 */
@ConfigurationProperties("walletplatform.sample-data")
record SampleDataProperties(
    @DefaultValue("false") boolean enabled, @DefaultValue List<String> tenants, String file) {}
