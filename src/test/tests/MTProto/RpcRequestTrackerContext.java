package test;

import mtproto.CombinatorIds;
import mtproto.MTProtoConnection.PendingRetryRequest;
import mtproto.RpcRequestTracker;

public class RpcRequestTrackerContext {
  private static PendingRetryRequest retry(int bytes) {
    return new PendingRetryRequest(new byte[bytes], true, true);
  }

  public static class MatchesExactRequestAndSequenceTest extends Test {
    public String label() {
      return "RPC tracking matches exact request and sequence and rejects an older result";
    }

    public void test() throws TestFailureException {
      RpcRequestTracker tracker = new RpcRequestTracker();
      PendingRetryRequest first = retry(4);
      PendingRetryRequest second = retry(8);

      tracker.register(4L, 1, CombinatorIds.upload_get_file, first);
      tracker.register(8L, 3, CombinatorIds.updates_get_state, null);
      expect(tracker.retry(4L, 1) == first, true);
      expect(tracker.retry(4L, 3) == null, true);
      expect(tracker.method(8L), CombinatorIds.updates_get_state);
      expect(tracker.retry(8L, 3) == null, true);

      tracker.register(12L, 5, CombinatorIds.upload_get_file, second);
      expect(tracker.method(4L), 0);
      expect(tracker.retire(4L) == null, true);
      expect(tracker.retry(12L, 5) == second, true);
      expect(tracker.retire(12L) == second, true);
      expect(tracker.retire(12L) == null, true);
      expect(tracker.method(8L), CombinatorIds.updates_get_state);
      tracker.cancel(CombinatorIds.updates_get_state);
      expect(tracker.method(8L), 0);
    }
  }

  public static class RejectsCapacityAndPayloadOverflowAtomicallyTest extends Test {
    public String label() {
      return "RPC slot and retry-byte limits preserve pending identities on rejection";
    }

    public void test() throws TestFailureException {
      RpcRequestTracker tracker = new RpcRequestTracker();
      PendingRetryRequest first = retry(8 * 1024 - 4);
      PendingRetryRequest last = retry(4);

      tracker.register(4L, 1, 1, first);
      for (int i = 2; i < 12; ++i) {
        tracker.register(i * 4L, i * 2 - 1, i, null);
      }
      tracker.register(48L, 23, 12, last);
      expectRejected(tracker, 4L, 25, 12, null);
      expectRejected(tracker, 51L, 25, 12, null);
      expectRejected(tracker, 0L, 25, 12, null);
      expectRejected(tracker, 52L, 25, 13, null);
      expectRejected(tracker, 52L, 25, 12, retry(5));
      expect(tracker.retry(4L, 1) == first, true);
      expect(tracker.retry(48L, 23) == last, true);
      expect(tracker.method(52L), 0);

      tracker.register(52L, 25, 12, last);
      expect(tracker.method(48L), 0);
      expect(tracker.retry(52L, 25) == last, true);
      tracker.cancel(1);
      tracker.register(56L, 27, 13, first);
      expect(tracker.retry(56L, 27) == first, true);
      tracker.clear();
      expect(tracker.method(52L), 0);
      expect(tracker.method(56L), 0);
      tracker.register(60L, 29, 1, retry(8 * 1024));
      expect(tracker.method(60L), 1);
    }

    private void expectRejected(RpcRequestTracker tracker, long id, int seqNo,
      int method, PendingRetryRequest retry) {
      try {
        tracker.register(id, seqNo, method, retry);
      } catch (IllegalArgumentException expected) {
        return;
      } catch (IllegalStateException expected) {
        return;
      }
      throw new TestFailureException("RPC request tracking accepted invalid or over-budget state.");
    }
  }

  public static class CancelledReplyCannotRetireFollowUpTest extends Test {
    public String label() {
      return "Cancelled and consumed RPC replies do not retire a chained follow-up";
    }

    public void test() throws TestFailureException {
      RpcRequestTracker tracker = new RpcRequestTracker();
      PendingRetryRequest nextChunk = retry(8);

      tracker.register(4L, 1, CombinatorIds.upload_get_file, retry(4));
      tracker.cancel(CombinatorIds.upload_get_file);
      tracker.register(8L, 3, CombinatorIds.upload_get_file, retry(4));
      expect(tracker.retire(4L) == null, true);
      expect(tracker.retire(8L) != null, true);

      tracker.register(12L, 5, CombinatorIds.upload_get_file, nextChunk);
      expect(tracker.retire(8L) == null, true);
      expect(tracker.retry(12L, 5) == nextChunk, true);
    }
  }
}
