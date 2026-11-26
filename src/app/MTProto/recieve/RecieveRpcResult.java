package mtproto.recieve;

import mtproto.CombinatorIds;
import mtproto.EncryptedResponse;
import mtproto.ProtocolLimits;
import support.Decode;

public final class RecieveRpcResult {
  public static final int REQUEST_ID_BYTES = 8;

  private RecieveRpcResult() {
  }

  /** Checks the rpc_result envelope before the result body is copied. */
  public static long requestId(EncryptedResponse message) {
    if (message == null || message.type != CombinatorIds.rpc_result ||
        message.data == null || message.data.length < REQUEST_ID_BYTES + 4 ||
        message.data.length - REQUEST_ID_BYTES > ProtocolLimits.MAX_INFLATED_BYTES) {
      throw new IllegalArgumentException("Invalid RPC result envelope.");
    }
    long id = Decode.Little.long_decode(message.data, 0);
    if (id == 0 || (id & 3L) != 0) {
      throw new IllegalArgumentException("Invalid RPC request message ID.");
    }
    return id;
  }
}
