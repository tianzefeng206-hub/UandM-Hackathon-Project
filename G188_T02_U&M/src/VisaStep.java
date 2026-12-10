/**
 * One step of the Student Pass renewal guide.
 * File format (data/visa_steps.txt): id|order|title|description
 */
public class VisaStep {
    private String id;
    private int order;
    private String title;
    private String description;

    public VisaStep(String id, int order, String title, String description) {
        this.id = id;
        this.order = order;
        this.title = title;
        this.description = description;
    }

    public String getId() { return id; }
    public int getOrder() { return order; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public void setOrder(int order) { this.order = order; }

    public String toFileLine() {
        return id + "|" + order + "|" + title + "|" + description;
    }
}
