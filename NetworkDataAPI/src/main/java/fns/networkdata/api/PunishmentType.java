package fns.networkdata.api;

public enum PunishmentType
{
    BAN("bans", "Banned"),
    MUTE("mutes", "Muted");

    private final String tableName;
    private final String displayName;

    PunishmentType(final String tableName, final String displayName)
    {
        this.tableName = tableName;
        this.displayName = displayName;
    }

    public String tableName()
    {
        return tableName;
    }

    public String displayName()
    {
        return displayName;
    }
}
