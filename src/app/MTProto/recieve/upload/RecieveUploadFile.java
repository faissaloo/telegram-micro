package mtproto.recieve.upload;

import mtproto.CombinatorIds;
import mtproto.Deserialize;
import mtproto.RPCResponse;
import mtproto.ProtocolLimits;
import support.Decode;

public final class RecieveUploadFile {
  public static final int KIND_NONE = 0;
  public static final int KIND_FILE = 1;
  public static final int KIND_CDN_REDIRECT = 2;

  public final int kind;
  public final int mtime;
  public final byte[] bytes;

  private RecieveUploadFile(int kind, int mtime, byte[] bytes) {
    this.kind = kind;
    this.mtime = mtime;
    this.bytes = bytes != null ? bytes : new byte[0];
  }

  public static RecieveUploadFile from_rpc_response(RPCResponse response) {
    if (response == null || response.body == null) {
      throw new IllegalArgumentException("Upload response is required.");
    }
    if (response.type == CombinatorIds.upload_file_cdn_redirect) {
      return new RecieveUploadFile(KIND_CDN_REDIRECT, 0, null);
    }
    if (response.type != CombinatorIds.upload_file) {
      throw new IllegalArgumentException("Unexpected upload.File constructor.");
    }

    byte[] body = response.body;
    int bytesOffset = 8;
    if (body.length <= bytesOffset) {
      throw new IllegalArgumentException("upload.File payload is truncated.");
    }

    if (Decode.Little.int_decode(body, 0) == 0) {
      throw new IllegalArgumentException("upload.File storage type is missing.");
    }
    if ((body[bytesOffset] & 0xff) == 255) {
      throw new IllegalArgumentException("Unsupported upload.File bytes length encoding.");
    }
    if (Deserialize.bytes_length_deserialize(body, bytesOffset) != body.length - bytesOffset) {
      throw new IllegalArgumentException("upload.File has trailing data.");
    }
    return new RecieveUploadFile(
      KIND_FILE,
      Decode.Little.int_decode(body, 4),
      Deserialize.bytes_deserialize(body, bytesOffset, ProtocolLimits.MAX_MEDIA_CHUNK_BYTES)
    );
  }
}
