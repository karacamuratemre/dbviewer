package tr.gov.gib.dbviewer.model;

public class ColumnInfo {
    private final String name;
    private final String dataType;

    public ColumnInfo(String name, String dataType) {
        this.name     = name;
        this.dataType = dataType;
    }

    public String getName()     { return name; }
    public String getDataType() { return dataType; }
}
