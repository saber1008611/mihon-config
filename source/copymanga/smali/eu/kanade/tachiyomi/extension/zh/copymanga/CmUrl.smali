.class public final Leu/kanade/tachiyomi/extension/zh/copymanga/CmUrl;
.super Ljava/lang/Object;
.source "CmUrl.java"


# direct methods
.method private constructor <init>()V
    .locals 0

    .line 11
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method public static normalize(Ljava/lang/String;)Ljava/lang/String;
    .locals 7

    if-eqz p0, :cond_80

    .line 15
    invoke-virtual {p0}, Ljava/lang/String;->length()I

    move-result v0

    if-nez v0, :cond_a

    goto/16 :goto_80

    :cond_a
    const/4 v0, 0x0

    const/4 v2, 0x0

    move-object v1, p0

    .line 20
    :goto_d
    const-string v3, "/"

    invoke-virtual {v1, v3}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z

    move-result v4

    if-eqz v4, :cond_21

    const/16 v4, 0x8

    if-ge v2, v4, :cond_21

    const/4 v3, 0x1

    .line 21
    invoke-virtual {v1, v3}, Ljava/lang/String;->substring(I)Ljava/lang/String;

    move-result-object v1

    add-int/lit8 v2, v2, 0x1

    goto :goto_d

    .line 24
    :cond_21
    const-string v2, "comic/"

    invoke-virtual {v1, v2}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z

    move-result v2

    if-eqz v2, :cond_2e

    const/4 v2, 0x6

    .line 25
    invoke-virtual {v1, v2}, Ljava/lang/String;->substring(I)Ljava/lang/String;

    move-result-object v1

    .line 27
    :cond_2e
    invoke-virtual {v1, v3}, Ljava/lang/String;->split(Ljava/lang/String;)[Ljava/lang/String;

    move-result-object v1

    .line 30
    array-length v2, v1

    const/4 v3, 0x0

    move-object v4, v3

    :goto_35
    if-ge v0, v2, :cond_47

    aget-object v5, v1, v0

    .line 31
    invoke-virtual {v5}, Ljava/lang/String;->length()I

    move-result v6

    if-nez v6, :cond_40

    goto :goto_44

    :cond_40
    if-nez v3, :cond_43

    move-object v3, v5

    :cond_43
    move-object v4, v5

    :goto_44
    add-int/lit8 v0, v0, 0x1

    goto :goto_35

    :cond_47
    if-eqz v3, :cond_84

    if-eqz v4, :cond_84

    .line 39
    invoke-virtual {v3, v4}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result v0

    if-eqz v0, :cond_52

    goto :goto_84

    :cond_52
    const/16 v0, 0x3a

    .line 42
    invoke-virtual {v3, v0}, Ljava/lang/String;->indexOf(I)I

    move-result v1

    if-gez v1, :cond_84

    invoke-virtual {v4, v0}, Ljava/lang/String;->indexOf(I)I

    move-result v0

    if-gez v0, :cond_84

    const/16 v0, 0x3f

    invoke-virtual {v3, v0}, Ljava/lang/String;->indexOf(I)I

    move-result v0

    if-ltz v0, :cond_69

    goto :goto_84

    .line 45
    :cond_69
    new-instance p0, Ljava/lang/StringBuilder;

    const-string v0, "/comic/"

    invoke-direct {p0, v0}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {p0, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    const-string v0, "/chapter/"

    invoke-virtual {p0, v0}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    invoke-virtual {p0, v4}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    invoke-virtual {p0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p0

    return-object p0

    :cond_80
    :goto_80
    if-nez p0, :cond_84

    .line 16
    const-string p0, ""

    :cond_84
    :goto_84
    return-object p0
.end method
