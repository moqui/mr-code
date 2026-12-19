package android.webkit;

import java.util.ArrayList;
import java.util.List;

public class WebBackForwardList {
    private final List<WebHistoryItem> items;
    private final int index;
    public WebBackForwardList(List<String> urls, int idx) {
        items = new ArrayList<>();
        for (String u : urls) items.add(new WebHistoryItem(u));
        index = idx;
    }
    public int getCurrentIndex() { return index; }
    public WebHistoryItem getItemAtIndex(int i) { return i >= 0 && i < items.size() ? items.get(i) : null; }
}
