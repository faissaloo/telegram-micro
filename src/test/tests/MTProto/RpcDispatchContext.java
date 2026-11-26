package test;

import crypto.SecureRandomPlus;
import mtproto.CombinatorIds;
import mtproto.EncryptedResponse;
import mtproto.MTProtoConnection;
import mtproto.Response;
import mtproto.RPCResponse;
import mtproto.Serializer;
import mtproto.TCPRequest;
import mtproto.handle.HandleRecieveRPCResult;

public class RpcDispatchContext {
  private static final class Connection extends MTProtoConnection {
    int packets;
    int replies;
    RPCResponse lastReply;
    boolean chain;
    long chainedId;

    Connection() {
      auth_key = new byte[256];
      random_number_generator = new SecureRandomPlus(new byte[32]);
      setBlankMTProtoHeader();
    }

    public void send(TCPRequest request) {
      ++packets;
    }

    public void trigger_callbacks(Response response) {
      ++replies;
      lastReply = (RPCResponse)response;
      if (chain) {
        chain = false;
        chainedId = request(CombinatorIds.upload_get_file, true);
      }
    }

    long request(int method, boolean retryable) {
      return sendEncryptedPayload((new Serializer()).append_int(method).end(),
        retryable, true, true);
    }

    void reply(long id) {
      byte[] data = (new Serializer()).append_long(id).append_int(CombinatorIds.bool_true).end();
      (new HandleRecieveRPCResult(this)).execute(
        new EncryptedResponse(0, 0, 1, 1, CombinatorIds.rpc_result, data));
    }
  }

  public static class LateResultAndChainedRetryTest extends Test {
    public String label() {
      return "RPC dispatch drops canceled replies and keeps a follow-up retry owned by its request";
    }

    public void test() throws TestFailureException {
      Connection connection = new Connection();
      long old = connection.request(CombinatorIds.upload_get_file, true);
      connection.cancelRpcRequest(CombinatorIds.upload_get_file);
      long replacement = connection.request(CombinatorIds.upload_get_file, true);

      connection.reply(old);
      expect(connection.replies, 0);
      expect(connection.retryRejectedRequest(old, 1, true, 99L), false);
      expect(connection.server_salt, 0L);

      connection.chain = true;
      connection.reply(replacement);
      expect(connection.replies, 1);
      expect(connection.lastReply.requestId, replacement);
      expect(connection.lastReply.requestMethod, CombinatorIds.upload_get_file);
      expect(connection.packets, 3);
      expect(connection.retryRejectedRequest(replacement, 3, true, 99L), false);
      expect(connection.retryRejectedRequest(connection.chainedId, 3, true, 99L), false);
      expect(connection.retryRejectedRequest(connection.chainedId, 5, true, 99L), true);
      expect(connection.packets, 4);
      expect(connection.server_salt, 99L);

      connection.reply(connection.chainedId);
      expect(connection.replies, 1);
      connection.reply(connection.last_message_id);
      expect(connection.replies, 2);
      expect(connection.lastReply.operationId(), connection.chainedId);
    }
  }

  public static class NonRetryableAndTruncatedResultTest extends Test {
    public String label() {
      return "Truncated RPC envelopes leave non-retryable request identities intact";
    }

    public void test() throws TestFailureException {
      Connection connection = new Connection();
      long id = connection.request(CombinatorIds.updates_get_state, false);
      byte[] truncated = (new Serializer()).append_long(id).end();
      boolean rejected = false;
      try {
        (new HandleRecieveRPCResult(connection)).execute(
          new EncryptedResponse(0, 0, 1, 1, CombinatorIds.rpc_result, truncated));
      } catch (IllegalArgumentException expected) {
        rejected = true;
      }
      expect(rejected, true);
      expect(connection.replies, 0);
      connection.reply(id);
      connection.reply(id);
      expect(connection.replies, 1);
      expect(connection.lastReply.requestMethod, CombinatorIds.updates_get_state);
    }
  }
}
