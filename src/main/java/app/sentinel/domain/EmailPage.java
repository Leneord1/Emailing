package app.sentinel.domain;

import java.util.List;

public record EmailPage(
        List<RawEmail> emails,
        String nextPageToken,
        String historyId,
        boolean historyExpired
) {
}
