package dev.walletplatform.ledger.transfer;

import dev.walletplatform.ledger.security.CallerContext;
import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.ledger.web.LedgerException;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the body of a transfer request. Written by hand and not bound to a class, for three
 * reasons: each field has its own error code; a text never counts as a number or a number as a
 * text; and an amount is never turned into a floating-point number, which would round it.
 */
@Component
class TransferRequestReader {

  private static final JsonMapper JSON =
      JsonMapper.builder()
          .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
          // Two amounts in one body: no telling which one the client means.
          .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
          .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
          .build();

  private final int maxBodySize;

  TransferRequestReader(@Value("${walletplatform.transfer.max-body-size}") DataSize maxBodySize) {
    this.maxBodySize = Math.toIntExact(maxBodySize.toBytes());
  }

  /** Fields that the contract does not have are ignored, as in the other direction. */
  TransferCommand read(CallerContext caller, String idempotencyKey, InputStream body) {
    var request = parse(body);
    var amount = request.get("amount");
    if (amount == null || !amount.isIntegralNumber() || !amount.canConvertToLong()) {
      throw new LedgerException(LedgerErrorCode.INVALID_AMOUNT);
    }
    return new TransferCommand(
        caller.tenantId(),
        caller.subject(),
        idempotencyKey,
        text(request.get("toWalletNumber"), LedgerErrorCode.INVALID_WALLET_NUMBER),
        amount.longValue(),
        text(request.get("currency"), LedgerErrorCode.INVALID_CURRENCY),
        request.has("note") ? text(request.get("note"), LedgerErrorCode.INVALID_NOTE) : null);
  }

  private JsonNode parse(InputStream body) {
    try {
      var bytes = body.readNBytes(maxBodySize + 1);
      if (bytes.length > maxBodySize) {
        throw new LedgerException(LedgerErrorCode.PAYLOAD_TOO_LARGE);
      }
      var request = JSON.readTree(bytes);
      if (request.isObject()) {
        return request;
      }
    } catch (IOException | JacksonException e) {
      // Not JSON, or the client stopped sending. Without the cause: it can quote the body.
    }
    throw new LedgerException(LedgerErrorCode.MALFORMED_BODY);
  }

  private static String text(JsonNode value, LedgerErrorCode otherwise) {
    if (value == null || !value.isString()) {
      throw new LedgerException(otherwise);
    }
    return value.stringValue();
  }
}
