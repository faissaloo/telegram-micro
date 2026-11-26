package mtproto.send.messages;

import mtproto.CombinatorIds;
import mtproto.MTProtoConnection;
import mtproto.send.SendEncrypted;
import reader.MessageListModel;

public final class SendEditMessage extends SendEncrypted {
  // An edited message must round-trip without truncation in the history cache.
  public static final int TEXT_MAX = MessageListModel.TEXT_MAX - 1;

  public SendEditMessage(SendGetDialogs.DialogInputPeer peer, int messageId, String text) {
    if (peer == null || messageId <= 0 || !isValidText(text)) {
      throw new IllegalArgumentException("Invalid text edit target or text.");
    }
    message_data.append_int(CombinatorIds.messages_edit_message)
      .append_int((1 << 11) | (1 << 1)) // message present; no link preview
      .append_raw_bytes(peer.serialize())
      .append_int(messageId)
      .append_string(text);
  }

  public static boolean isValidText(String text) {
    return text != null && text.length() <= TEXT_MAX && text.trim().length() != 0;
  }

  public long sendTracked(MTProtoConnection connection) {
    return connection.sendEncryptedPayload(message_data.end(), true, true, true);
  }
}
