package android.os;
public class CancellationSignal {
    volatile boolean canceled;
    public void cancel() { canceled = true; }
    public boolean isCanceled() { return canceled; }
    public void throwIfCanceled() { if (canceled) throw new OperationCanceledException(); }
}
