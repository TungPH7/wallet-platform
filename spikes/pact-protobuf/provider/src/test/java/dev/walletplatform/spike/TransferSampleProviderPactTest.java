package dev.walletplatform.spike;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/** Verifies the contract written by the TypeScript consumer against a message built in Java. */
@Provider("spike-wallet-ledger")
@PactFolder("../pacts")
class TransferSampleProviderPactTest {

  // The plugin adds the message name to the content type it writes into the contract, and Pact-JVM
  // compares the whole value.
  private static final String CONTENT_TYPE =
      "application/protobuf;message=.spike.v1.TransferSample";

  @BeforeEach
  void useMessageTarget(PactVerificationContext context) {
    context.setTarget(new MessageTestTarget());
  }

  @TestTemplate
  @ExtendWith(PactVerificationInvocationContextProvider.class)
  void providerMessageMatchesTheContract(PactVerificationContext context) {
    context.verifyInteraction();
  }

  @PactVerifyProvider("a completed transfer sample")
  public MessageAndMetadata completedTransferSample() {
    String kind = System.getProperty("spike.message", "valid");
    return new MessageAndMetadata(
        SampleMessages.create(kind).toByteArray(), Map.of("contentType", CONTENT_TYPE));
  }
}
