package dev.walletplatform.gateway;

/** A request that the gateway refuses, with the code that the client gets. */
class GatewayException extends RuntimeException {

  private final GatewayErrorCode code;

  GatewayException(GatewayErrorCode code) {
    this(code, null);
  }

  GatewayException(GatewayErrorCode code, Throwable cause) {
    super(code.name(), cause);
    this.code = code;
  }

  GatewayErrorCode code() {
    return code;
  }
}
