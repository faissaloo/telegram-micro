package mtproto;

import support.ArrayPlus;
import support.Decode;

public class RPCResponse extends Response {
  public static RPCResponse from_bytes(byte[] response) {
    return fromBytes(response, 0, 0, 0, null);
  }

  public static RPCResponse fromBytes(byte[] response, int offset, long requestId,
      int requestMethod, MTProtoConnection.PendingRetryRequest retryRequest) {
    if (response == null || offset < 0 || offset > response.length - 4 ||
        response.length - offset > ProtocolLimits.MAX_INFLATED_BYTES) {
      throw new IllegalArgumentException("Invalid RPC response length.");
    }
    int type = Decode.Little.int_decode(response, offset);
    int bodyOffset = offset + 4;
    byte[] body = ArrayPlus.subarray(response, bodyOffset, response.length - bodyOffset);
    return new RPCResponse(type, body, requestId, requestMethod, retryRequest);
  }
  
  public byte[] body;
  public final long requestId;
  public final int requestMethod;
  public final MTProtoConnection.PendingRetryRequest retryRequest;

  public long operationId() {
    return retryRequest != null && retryRequest.firstMessageId != 0
      ? retryRequest.firstMessageId : requestId;
  }
  
  public RPCResponse(int type, byte[] body) {
    this(type, body, 0, 0, null);
  }

  private RPCResponse(int type, byte[] body, long requestId, int requestMethod,
      MTProtoConnection.PendingRetryRequest retryRequest) {
    this.type = type;
    this.body = body;
    this.requestId = requestId;
    this.requestMethod = requestMethod;
    this.retryRequest = retryRequest;
  }
}
