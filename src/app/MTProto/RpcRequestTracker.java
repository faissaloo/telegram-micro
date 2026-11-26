package mtproto;

import mtproto.MTProtoConnection.PendingRetryRequest;

/** Connection-local response identities and a bounded budget for repeatable requests. */
public final class RpcRequestTracker {
  public static final int CAPACITY = 12;
  public static final int MAX_RETRY_BYTES = 8 * 1024;

  private final long[] ids = new long[CAPACITY];
  private final int[] seqNos = new int[CAPACITY];
  private final int[] methods = new int[CAPACITY];
  private final PendingRetryRequest[] retries = new PendingRetryRequest[CAPACITY];
  private int retainedRetryBytes;

  /** A newer request supersedes the same method. The caller transfers retry bytes. */
  public synchronized void register(long id, int seqNo, int method, PendingRetryRequest retry) {
    if (id == 0 || (id & 3L) != 0 || method == 0 || (retry != null && retry.payload == null)) {
      throw new IllegalArgumentException("Invalid RPC request identity or retry payload.");
    }
    if (indexOfId(id) >= 0) {
      throw new IllegalArgumentException("RPC request ID is already pending.");
    }

    int index = indexOfMethod(method);
    if (index < 0) {
      index = indexOfMethod(0);
    }
    if (index < 0) {
      throw new IllegalStateException("Pending RPC request limit reached.");
    }

    int retryBytes = sizeOf(retry);
    int remainingBytes = MAX_RETRY_BYTES - retainedRetryBytes + sizeOf(retries[index]);
    if (retryBytes > remainingBytes) {
      throw new IllegalStateException("Pending RPC retry bytes exceed the device budget.");
    }

    retainedRetryBytes = MAX_RETRY_BYTES - remainingBytes + retryBytes;
    ids[index] = id;
    seqNos[index] = seqNo;
    methods[index] = method;
    retries[index] = retry;
  }

  public synchronized int method(long id) {
    int index = indexOfId(id);
    return index >= 0 ? methods[index] : 0;
  }

  public synchronized PendingRetryRequest retry(long id, int seqNo) {
    int index = indexOfId(id);
    return index >= 0 && seqNos[index] == seqNo ? retries[index] : null;
  }

  public synchronized PendingRetryRequest retire(long id) {
    int index = indexOfId(id);
    return index >= 0 ? remove(index) : null;
  }

  public synchronized void cancel(int method) {
    if (method != 0) {
      int index = indexOfMethod(method);
      if (index >= 0) {
        remove(index);
      }
    }
  }

  public synchronized void clear() {
    for (int i = 0; i < CAPACITY; ++i) {
      remove(i);
    }
  }

  private int indexOfId(long id) {
    if (id != 0) {
      for (int i = 0; i < CAPACITY; ++i) {
        if (ids[i] == id) {
          return i;
        }
      }
    }
    return -1;
  }

  private int indexOfMethod(int method) {
    for (int i = 0; i < CAPACITY; ++i) {
      if (methods[i] == method) {
        return i;
      }
    }
    return -1;
  }

  private PendingRetryRequest remove(int index) {
    PendingRetryRequest retry = retries[index];
    retainedRetryBytes -= sizeOf(retry);
    ids[index] = 0;
    seqNos[index] = 0;
    methods[index] = 0;
    retries[index] = null;
    return retry;
  }

  private static int sizeOf(PendingRetryRequest retry) {
    return retry != null ? retry.payload.length : 0;
  }
}
