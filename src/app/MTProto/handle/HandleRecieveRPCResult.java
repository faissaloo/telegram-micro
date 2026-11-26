package mtproto.handle;

import mtproto.MTProtoConnection;
import mtproto.Response;
import mtproto.EncryptedResponse;
import mtproto.recieve.RecieveRpcResult;
import mtproto.CombinatorIds;

public class HandleRecieveRPCResult extends MTProtoCallback {
  public HandleRecieveRPCResult(MTProtoConnection connection) {
    super(CombinatorIds.rpc_result, connection);
  }
  
  public void execute(Response response) {
    EncryptedResponse encrypted_response = (EncryptedResponse)response;
    connection.dispatchRpcResult(RecieveRpcResult.requestId(encrypted_response),
      encrypted_response.data, RecieveRpcResult.REQUEST_ID_BYTES);
  }
}
