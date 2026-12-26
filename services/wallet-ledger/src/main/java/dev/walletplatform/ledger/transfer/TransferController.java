package dev.walletplatform.ledger.transfer;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.walletplatform.ledger.security.CallerContext;
import java.io.InputStream;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TransferController {

  private final TransferService service;
  private final TransferRequestReader reader;

  TransferController(TransferService service, TransferRequestReader reader) {
    this.service = service;
    this.reader = reader;
  }

  @PostMapping(path = "/v1/transfers", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Transfer> transfer(
      CallerContext caller,
      @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
      InputStream body) {
    var result = service.transfer(reader.read(caller, idempotencyKey, body));
    var response =
        result.replayed()
            ? ResponseEntity.ok().header("Idempotent-Replayed", "true")
            : ResponseEntity.status(HttpStatus.CREATED);
    return response.body(Transfer.of(result));
  }

  /** The schema {@code Transfer} of the contract. The note is left out when there is none. */
  record Transfer(
      UUID transferId,
      long amount,
      String currency,
      String fromWalletNumber,
      String toWalletNumber,
      @JsonInclude(JsonInclude.Include.NON_NULL) String note,
      Instant createdAt) {

    static Transfer of(TransferResult result) {
      return new Transfer(
          result.transferId(),
          result.amount(),
          result.currency(),
          result.fromWalletNumber(),
          result.toWalletNumber(),
          result.note(),
          result.createdAt());
    }
  }
}
