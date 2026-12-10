.class public final Leu/kanade/tachiyomi/extension/zh/copymanga/HotFilter;
.super Ljava/lang/Object;
.source "HotFilter.java"


# static fields
.field private static final HOT_TOKENS:[Ljava/lang/String;


# direct methods
.method static constructor <clinit>()V
    .locals 6

    .line 18
    const-string v4, "fgjfghkk"

    const-string v5, "elfgjfghkk"

    const-string v0, "\u71b1\u8fa3"

    const-string v1, "\u70ed\u8fa3"

    const-string v2, "hotmanga"

    const-string v3, "2024manga"

    filled-new-array/range {v0 .. v5}, [Ljava/lang/String;

    move-result-object v0

    sput-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/HotFilter;->HOT_TOKENS:[Ljava/lang/String;

    return-void
.end method

.method private constructor <init>()V
    .locals 0

    .line 16
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method public static filter([Ljava/lang/String;)[Ljava/lang/String;
    .locals 6

    .line 24
    if-nez p0, :cond_0

    .line 25
    const/4 p0, 0x0

    return-object p0

    .line 27
    :cond_0
    new-instance v0, Ljava/util/ArrayList;

    array-length v1, p0

    invoke-direct {v0, v1}, Ljava/util/ArrayList;-><init>(I)V

    .line 28
    array-length v1, p0

    const/4 v2, 0x0

    const/4 v3, 0x0

    :goto_0
    if-ge v3, v1, :cond_3

    aget-object v4, p0, v3

    .line 29
    if-nez v4, :cond_1

    .line 30
    goto :goto_1

    .line 32
    :cond_1
    invoke-static {v4}, Leu/kanade/tachiyomi/extension/zh/copymanga/HotFilter;->isHot(Ljava/lang/String;)Z

    move-result v5

    if-nez v5, :cond_2

    .line 33
    invoke-interface {v0, v4}, Ljava/util/List;->add(Ljava/lang/Object;)Z

    .line 28
    :cond_2
    :goto_1
    add-int/lit8 v3, v3, 0x1

    goto :goto_0

    .line 36
    :cond_3
    new-array p0, v2, [Ljava/lang/String;

    invoke-interface {v0, p0}, Ljava/util/List;->toArray([Ljava/lang/Object;)[Ljava/lang/Object;

    move-result-object p0

    check-cast p0, [Ljava/lang/String;

    return-object p0
.end method

.method private static isHot(Ljava/lang/String;)Z
    .locals 5

    .line 40
    sget-object v0, Ljava/util/Locale;->ROOT:Ljava/util/Locale;

    invoke-virtual {p0, v0}, Ljava/lang/String;->toLowerCase(Ljava/util/Locale;)Ljava/lang/String;

    move-result-object p0

    .line 41
    sget-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/HotFilter;->HOT_TOKENS:[Ljava/lang/String;

    array-length v1, v0

    const/4 v2, 0x0

    const/4 v3, 0x0

    :goto_0
    if-ge v3, v1, :cond_1

    aget-object v4, v0, v3

    .line 42
    invoke-virtual {p0, v4}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v4

    if-eqz v4, :cond_0

    .line 43
    const/4 p0, 0x1

    return p0

    .line 41
    :cond_0
    add-int/lit8 v3, v3, 0x1

    goto :goto_0

    .line 46
    :cond_1
    return v2
.end method
