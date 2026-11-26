package mtproto.handle;

import mtproto.MTProtoConnection;
import mtproto.Response;
import mtproto.RPCResponse;
import mtproto.EncryptedResponse;
import mtproto.CombinatorIds;
import mtproto.recieve.service.RecieveFutureSalts;

public class HandleRecieveFutureSalts extends MTProtoCallback {
  public HandleRecieveFutureSalts(MTProtoConnection connection) {
    super(CombinatorIds.future_salts, connection);
  }

  public void execute(Response response) {
    RPCResponse rpc_response = response instanceof EncryptedResponse
      ? new RPCResponse(response.type, ((EncryptedResponse)response).data)
      : (RPCResponse)response;
    RecieveFutureSalts future_salts = RecieveFutureSalts.from_rpc_response(rpc_response);
    if (rpc_response.requestId != 0
        ? rpc_response.requestMethod != CombinatorIds.get_future_salts ||
          rpc_response.requestId != future_salts.req_msg_id
        : !connection.completeDirectRequest(future_salts.req_msg_id, CombinatorIds.get_future_salts)) {
      return;
    }
    connection.future_salts_request_inflight = false;
    connection.cacheFutureSalts(future_salts);
    System.out.println(
      "FUTURE SALTS READY: count=" + Integer.toString(connection.future_salt_count) +
      " now=" + Integer.toString(future_salts.now)
    );
  }
}
