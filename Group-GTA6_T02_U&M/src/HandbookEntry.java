/**
 * HandbookEntry is one student handbook (one academic session).
 * "link" is the page students open to read online; "downloadLink" is an
 * optional direct download of the PDF (for files too big to preview online).
 *
 * File format (data/handbook.txt):
 * session|title|link|downloadLink|description      (downloadLink may be empty)
 */
public class HandbookEntry {
    private String session;       // e.g. "2026/2027"
    private String title;         // e.g. "FSKTM Undergraduate Handbook 2026/2027"
    private String link;          // page to open in the browser
    private String downloadLink;  // direct PDF download, or "" if none
    private String description;   // short introduction shown before opening

    public HandbookEntry(String session, String title, String link, String downloadLink, String description) {
        this.session = session;
        this.title = title;
        this.link = link;
        this.downloadLink = downloadLink;
        this.description = description;
    }

    public String getSession() { return session; }
    public String getTitle() { return title; }
    public String getLink() { return link; }
    public String getDownloadLink() { return downloadLink; }
    public String getDescription() { return description; }

    public boolean hasDownload() {
        return downloadLink != null && !downloadLink.isEmpty();
    }

    public String toFileLine() {
        return session + "|" + title + "|" + link + "|" + downloadLink + "|" + description;
    }
}
