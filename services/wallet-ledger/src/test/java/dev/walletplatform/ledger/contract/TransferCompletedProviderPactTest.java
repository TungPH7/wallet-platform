package dev.walletplatform.ledger.contract;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import dev.walletplatform.ledger.SampleUsers;
import dev.walletplatform.ledger.outbox.CompletedTransfer;
import dev.walletplatform.ledger.outbox.TransferEvents;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Checks the event of a transfer against the contracts that its consumers wrote. Only the Maven
 * profile pact-provider runs it: the contracts are files that the Nx target pact-generate of each
 * consumer makes, and without them this fails.
 */
@Tag("pact-provider")
@Provider("wallet-ledger")
@PactFolder("../notification/pacts")
class TransferCompletedProviderPactTest {

  @BeforeEach
  void verifyMessages(PactVerificationContext context) {
    context.setTarget(new MessageTestTarget());
  }

  @TestTemplate
  @ExtendWith(PactVerificationInvocationContextProvider.class)
  void verifyTransferCompletedContract_IT21(PactVerificationContext context) {
    context.verifyInteraction();
  }

  @PactVerifyProvider("a completed transfer")
  public MessageAndMetadata completedTransfer() {
    var users = SampleUsers.ofFirstTenant();
    var sender = users.get(0);
    var recipient = users.get(1);
    var event =
        TransferEvents.of(
            new CompletedTransfer(
                sender.tenantId(),
                UUID.randomUUID(),
                sender.walletNumber(),
                recipient.walletNumber(),
                sender.id(),
                recipient.id(),
                150_000,
                "VND",
                Instant.parse("2027-01-15T08:00:00.123456Z")));
    var messageType = TransferCompleted.getDescriptor().getFullName();
    return new MessageAndMetadata(
        event.toByteArray(), Map.of("contentType", "application/protobuf;message=." + messageType));
  }
}
