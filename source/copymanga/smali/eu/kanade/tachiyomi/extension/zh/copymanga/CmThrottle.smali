.class public final Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;
.super Ljava/lang/Object;
.source "CmThrottle.java"

# interfaces
.implements Lokhttp3/Interceptor;


# static fields
.field private static final MIN_GAP_MS:J = 0x12cL

.field private static final PENALTY_MS:J = 0xea60L

.field private static final TAG:Ljava/lang/String; = "CmThrottle"

.field private static blockedUntil:J

.field private static lastRequestAt:J


# direct methods
.method static constructor <clinit>()V
    .locals 2

    .line 34
    const-wide/16 v0, 0x0

    sput-wide v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->lastRequestAt:J

    .line 35
    sput-wide v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->blockedUntil:J

    return-void
.end method

.method public constructor <init>()V
    .locals 0

    .line 24
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method private static isApiHost(Ljava/lang/String;)Z
    .locals 2

    .line 38
    const/4 v0, 0x0

    if-nez p0, :cond_0

    return v0

    .line 39
    :cond_0
    const-string v1, "api."

    invoke-virtual {p0, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z

    move-result v1

    if-nez v1, :cond_1

    const-string v1, "mapi."

    invoke-virtual {p0, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z

    move-result v1

    if-nez v1, :cond_1

    const-string v1, "copy20"

    invoke-virtual {p0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v1

    if-nez v1, :cond_1

    .line 40
    const-string v1, "mangacopy"

    invoke-virtual {p0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v1

    if-nez v1, :cond_1

    const-string v1, "copy-manga"

    invoke-virtual {p0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result p0

    if-eqz p0, :cond_2

    :cond_1
    const/4 v0, 0x1

    .line 39
    :cond_2
    return v0
.end method


# virtual methods
.method public intercept(Lokhttp3/Interceptor$Chain;)Lokhttp3/Response;
    .locals 7
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/io/IOException;
        }
    .end annotation

    .line 45
    invoke-interface {p1}, Lokhttp3/Interceptor$Chain;->request()Lokhttp3/Request;

    move-result-object v0

    .line 46
    invoke-virtual {v0}, Lokhttp3/Request;->url()Lokhttp3/HttpUrl;

    move-result-object v1

    invoke-virtual {v1}, Lokhttp3/HttpUrl;->host()Ljava/lang/String;

    move-result-object v1

    .line 48
    invoke-static {v1}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->isApiHost(Ljava/lang/String;)Z

    move-result v1

    if-nez v1, :cond_0

    .line 49
    invoke-interface {p1, v0}, Lokhttp3/Interceptor$Chain;->proceed(Lokhttp3/Request;)Lokhttp3/Response;

    move-result-object p1

    return-object p1

    .line 52
    :cond_0
    invoke-static {}, Ljava/lang/System;->currentTimeMillis()J

    move-result-wide v1

    .line 53
    sget-wide v3, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->blockedUntil:J

    cmp-long v5, v1, v3

    if-ltz v5, :cond_5

    .line 59
    const-class v3, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;

    monitor-enter v3

    .line 60
    :try_start_0
    sget-wide v1, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->lastRequestAt:J

    const-wide/16 v4, 0x12c

    add-long/2addr v1, v4

    invoke-static {}, Ljava/lang/System;->currentTimeMillis()J

    move-result-wide v4
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_1

    sub-long/2addr v1, v4

    .line 61
    const-wide/16 v4, 0x0

    cmp-long v6, v1, v4

    if-lez v6, :cond_1

    .line 63
    :try_start_1
    invoke-static {v1, v2}, Ljava/lang/Thread;->sleep(J)V
    :try_end_1
    .catch Ljava/lang/InterruptedException; {:try_start_1 .. :try_end_1} :catch_0
    .catchall {:try_start_1 .. :try_end_1} :catchall_1

    .line 66
    goto :goto_0

    .line 64
    :catch_0
    move-exception v1

    .line 65
    :try_start_2
    invoke-static {}, Ljava/lang/Thread;->currentThread()Ljava/lang/Thread;

    move-result-object v1

    invoke-virtual {v1}, Ljava/lang/Thread;->interrupt()V

    .line 68
    :cond_1
    :goto_0
    invoke-static {}, Ljava/lang/System;->currentTimeMillis()J

    move-result-wide v1

    sput-wide v1, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->lastRequestAt:J

    .line 69
    monitor-exit v3
    :try_end_2
    .catchall {:try_start_2 .. :try_end_2} :catchall_1

    .line 71
    invoke-interface {p1, v0}, Lokhttp3/Interceptor$Chain;->proceed(Lokhttp3/Request;)Lokhttp3/Response;

    move-result-object p1

    .line 73
    invoke-virtual {p1}, Lokhttp3/Response;->code()I

    move-result v1

    const/16 v2, 0xd2

    const-wide/32 v3, 0xea60

    if-eq v1, v2, :cond_4

    .line 81
    invoke-virtual {p1}, Lokhttp3/Response;->code()I

    move-result v1

    const/16 v2, 0xc8

    if-ne v1, v2, :cond_3

    .line 84
    const-wide/16 v1, 0x1000

    :try_start_3
    invoke-virtual {p1, v1, v2}, Lokhttp3/Response;->peekBody(J)Lokhttp3/ResponseBody;

    move-result-object v1

    invoke-virtual {v1}, Lokhttp3/ResponseBody;->string()Ljava/lang/String;

    move-result-object v1
    :try_end_3
    .catchall {:try_start_3 .. :try_end_3} :catchall_0

    .line 87
    nop

    .line 88
    const-string v2, "\"code\":210"

    invoke-virtual {v1, v2}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v1

    if-nez v1, :cond_2

    goto :goto_1

    .line 89
    :cond_2
    invoke-virtual {p1}, Lokhttp3/Response;->close()V

    .line 90
    invoke-static {}, Ljava/lang/System;->currentTimeMillis()J

    move-result-wide v1

    add-long/2addr v1, v3

    sput-wide v1, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->blockedUntil:J

    .line 91
    const-string p1, "CmThrottle"

    new-instance v1, Ljava/lang/StringBuilder;

    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V

    const-string v2, "210 anti-crack hit on "

    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v1

    invoke-virtual {v0}, Lokhttp3/Request;->url()Lokhttp3/HttpUrl;

    move-result-object v0

    invoke-virtual {v1, v0}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v0

    invoke-static {p1, v0}, Landroid/util/Log;->e(Ljava/lang/String;Ljava/lang/String;)I

    .line 92
    new-instance p1, Ljava/io/IOException;

    const-string v0, "\u62f7\u8c9d\u6f2b\u756b\uff1a\u670d\u52d9\u7aef\u5224\u5b9a\u70ba\u7834\u89e3\u7248\u672c\uff08210\uff09\uff0c\u5df2\u81ea\u52d5\u66ab\u505c\u8acb\u6c42\u3002\u8acb\u7b49\u5f85\u7d04 1 \u5c0f\u6642\uff08\u6216\u5207\u63db\u7db2\u7d61\uff09\u5f8c\u518d\u8a66"

    invoke-direct {p1, v0}, Ljava/io/IOException;-><init>(Ljava/lang/String;)V

    throw p1

    .line 85
    :catchall_0
    move-exception v0

    .line 86
    return-object p1

    .line 97
    :cond_3
    :goto_1
    return-object p1

    .line 74
    :cond_4
    invoke-virtual {p1}, Lokhttp3/Response;->close()V

    .line 75
    invoke-static {}, Ljava/lang/System;->currentTimeMillis()J

    move-result-wide v1

    add-long/2addr v1, v3

    sput-wide v1, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->blockedUntil:J

    .line 76
    const-string p1, "CmThrottle"

    new-instance v1, Ljava/lang/StringBuilder;

    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V

    const-string v2, "210 anti-crack hit (http 210) on "

    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v1

    invoke-virtual {v0}, Lokhttp3/Request;->url()Lokhttp3/HttpUrl;

    move-result-object v0

    invoke-virtual {v1, v0}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v0

    invoke-static {p1, v0}, Landroid/util/Log;->e(Ljava/lang/String;Ljava/lang/String;)I

    .line 77
    new-instance p1, Ljava/io/IOException;

    const-string v0, "\u62f7\u8c9d\u6f2b\u756b\uff1a\u670d\u52d9\u7aef\u5224\u5b9a\u70ba\u7834\u89e3\u7248\u672c\uff08HTTP 210\uff09\uff0c\u5df2\u81ea\u52d5\u66ab\u505c\u8acb\u6c42\u3002\u8acb\u7b49\u5f85\u7d04 1 \u5c0f\u6642\uff08\u6216\u5207\u63db\u7db2\u7d61\uff09\u5f8c\u518d\u8a66"

    invoke-direct {p1, v0}, Ljava/io/IOException;-><init>(Ljava/lang/String;)V

    throw p1

    .line 69
    :catchall_1
    move-exception p1

    :try_start_4
    monitor-exit v3
    :try_end_4
    .catchall {:try_start_4 .. :try_end_4} :catchall_1

    throw p1

    .line 54
    :cond_5
    sget-wide v3, Leu/kanade/tachiyomi/extension/zh/copymanga/CmThrottle;->blockedUntil:J

    sub-long/2addr v3, v1

    const-wide/16 v0, 0x3e8

    div-long/2addr v3, v0

    const-wide/16 v0, 0x1

    add-long/2addr v3, v0

    .line 55
    new-instance p1, Ljava/io/IOException;

    new-instance v0, Ljava/lang/StringBuilder;

    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V

    const-string v1, "\u62f7\u8c9d\u6f2b\u756b\uff1aIP \u88ab\u670d\u52d9\u7aef\u9650\u6d41\uff08210\uff09\uff0c\u8acb\u7b49\u5f85\u7d04 "

    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {v0, v3, v4}, Ljava/lang/StringBuilder;->append(J)Ljava/lang/StringBuilder;

    move-result-object v0

    const-string v1, " \u79d2\u5f8c\u518d\u8a66\uff0c\u6216\u5207\u63db\u7db2\u7d61\uff0f\u7bc0\u9ede\u5f8c\u91cd\u8a66"

    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v0

    invoke-direct {p1, v0}, Ljava/io/IOException;-><init>(Ljava/lang/String;)V

    throw p1
.end method
