.class public final Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;
.super Ljava/lang/Object;
.source "CmLogin.java"


# annotations
.annotation system Ldalvik/annotation/MemberClasses;
    value = {
        Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin$AuthInterceptor;
    }
.end annotation


# static fields
.field private static final DEFAULT_TOKEN:Ljava/lang/String; = "dfdeef4a3092d1ba1387c52cb3e6d254cea639b9"

.field private static final HOSTS:[Ljava/lang/String;

.field private static final KEY_OWNER:Ljava/lang/String; = "cm_token_owner"

.field public static final KEY_PASS:Ljava/lang/String; = "cm_password"

.field private static final KEY_TOKEN:Ljava/lang/String; = "cm_token"

.field public static final KEY_USER:Ljava/lang/String; = "cm_account"

.field private static final LOGIN_LOCK:Ljava/util/concurrent/locks/ReentrantLock;

.field private static final TAG:Ljava/lang/String; = "CmLogin"

.field private static final UA:Ljava/lang/String; = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

.field private static final UTF8:Ljava/nio/charset/Charset;

.field private static volatile cached:Ljava/lang/String;

.field private static volatile tried:Z


# direct methods
.method static constructor <clinit>()V
    .locals 6

    .line 32
    const-string v4, "https://api.copy-manga.com"

    const-string v5, "https://api.copy2000.online"

    const-string v0, "https://api.copy202602.com"

    const-string v1, "https://api.manga2026.xyz"

    const-string v2, "https://mapi.mangacopy.com"

    const-string v3, "https://api.mangacopy.com"

    filled-new-array/range {v0 .. v5}, [Ljava/lang/String;

    move-result-object v0

    sput-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->HOSTS:[Ljava/lang/String;

    .line 46
    const-string v0, "UTF-8"

    invoke-static {v0}, Ljava/nio/charset/Charset;->forName(Ljava/lang/String;)Ljava/nio/charset/Charset;

    move-result-object v0

    sput-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->UTF8:Ljava/nio/charset/Charset;

    .line 51
    const/4 v0, 0x0

    sput-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    .line 52
    const/4 v0, 0x0

    sput-boolean v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->tried:Z

    .line 53
    new-instance v0, Ljava/util/concurrent/locks/ReentrantLock;

    invoke-direct {v0}, Ljava/util/concurrent/locks/ReentrantLock;-><init>()V

    sput-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->LOGIN_LOCK:Ljava/util/concurrent/locks/ReentrantLock;

    return-void
.end method

.method private constructor <init>()V
    .locals 0

    .line 55
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    .line 56
    return-void
.end method

.method private static doLogin(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    .locals 11

    .line 136
    invoke-static {}, Ljava/lang/Math;->random()D

    move-result-wide v0

    const-wide v2, 0x412b774000000000L    # 900000.0

    mul-double v0, v0, v2

    double-to-int v0, v0

    const v1, 0x186a0

    add-int/2addr v0, v1

    invoke-static {v0}, Ljava/lang/String;->valueOf(I)Ljava/lang/String;

    move-result-object v0

    .line 137
    new-instance v1, Ljava/lang/StringBuilder;

    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V

    invoke-virtual {v1, p2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    const-string v1, "-"

    invoke-virtual {p2, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    invoke-virtual {p2, v0}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    invoke-virtual {p2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p2

    sget-object v1, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->UTF8:Ljava/nio/charset/Charset;

    invoke-virtual {p2, v1}, Ljava/lang/String;->getBytes(Ljava/nio/charset/Charset;)[B

    move-result-object p2

    const/4 v1, 0x2

    invoke-static {p2, v1}, Landroid/util/Base64;->encodeToString([BI)Ljava/lang/String;

    move-result-object p2

    .line 138
    new-instance v2, Lokhttp3/FormBody$Builder;

    invoke-direct {v2}, Lokhttp3/FormBody$Builder;-><init>()V

    .line 139
    const-string v3, "username"

    invoke-virtual {v2, v3, p1}, Lokhttp3/FormBody$Builder;->add(Ljava/lang/String;Ljava/lang/String;)Lokhttp3/FormBody$Builder;

    move-result-object p1

    .line 140
    const-string v2, "password"

    invoke-virtual {p1, v2, p2}, Lokhttp3/FormBody$Builder;->add(Ljava/lang/String;Ljava/lang/String;)Lokhttp3/FormBody$Builder;

    move-result-object p1

    .line 141
    const-string p2, "salt"

    invoke-virtual {p1, p2, v0}, Lokhttp3/FormBody$Builder;->add(Ljava/lang/String;Ljava/lang/String;)Lokhttp3/FormBody$Builder;

    move-result-object p1

    .line 142
    const-string p2, "platform"

    const-string v0, "2"

    invoke-virtual {p1, p2, v0}, Lokhttp3/FormBody$Builder;->add(Ljava/lang/String;Ljava/lang/String;)Lokhttp3/FormBody$Builder;

    move-result-object p1

    .line 143
    const-string p2, "version"

    const-string v0, "3.1.1"

    invoke-virtual {p1, p2, v0}, Lokhttp3/FormBody$Builder;->add(Ljava/lang/String;Ljava/lang/String;)Lokhttp3/FormBody$Builder;

    move-result-object p1

    .line 144
    const-string p2, "source"

    const-string v0, ""

    invoke-virtual {p1, p2, v0}, Lokhttp3/FormBody$Builder;->add(Ljava/lang/String;Ljava/lang/String;)Lokhttp3/FormBody$Builder;

    move-result-object p1

    .line 145
    invoke-virtual {p1}, Lokhttp3/FormBody$Builder;->build()Lokhttp3/FormBody;

    move-result-object p1

    .line 146
    new-instance p2, Lokhttp3/OkHttpClient$Builder;

    invoke-direct {p2}, Lokhttp3/OkHttpClient$Builder;-><init>()V

    sget-object v2, Ljava/util/concurrent/TimeUnit;->SECONDS:Ljava/util/concurrent/TimeUnit;

    .line 147
    const-wide/16 v3, 0x3

    invoke-virtual {p2, v3, v4, v2}, Lokhttp3/OkHttpClient$Builder;->connectTimeout(JLjava/util/concurrent/TimeUnit;)Lokhttp3/OkHttpClient$Builder;

    move-result-object p2

    sget-object v2, Ljava/util/concurrent/TimeUnit;->SECONDS:Ljava/util/concurrent/TimeUnit;

    .line 148
    const-wide/16 v3, 0x4

    invoke-virtual {p2, v3, v4, v2}, Lokhttp3/OkHttpClient$Builder;->readTimeout(JLjava/util/concurrent/TimeUnit;)Lokhttp3/OkHttpClient$Builder;

    move-result-object p2

    .line 149
    invoke-virtual {p2}, Lokhttp3/OkHttpClient$Builder;->build()Lokhttp3/OkHttpClient;

    move-result-object p2

    .line 150
    const-string v2, "/api/v1/login"

    const-string v3, "/api/v3/login"

    filled-new-array {v2, v3}, [Ljava/lang/String;

    move-result-object v2

    const/4 v3, 0x0

    const/4 v4, 0x0

    :goto_0
    if-ge v4, v1, :cond_8

    aget-object v5, v2, v4

    .line 151
    new-instance v6, Lokhttp3/Request$Builder;

    invoke-direct {v6}, Lokhttp3/Request$Builder;-><init>()V

    new-instance v7, Ljava/lang/StringBuilder;

    invoke-direct {v7}, Ljava/lang/StringBuilder;-><init>()V

    invoke-virtual {v7, p0}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v7

    invoke-virtual {v7, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v7

    invoke-virtual {v7}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v7

    .line 152
    invoke-virtual {v6, v7}, Lokhttp3/Request$Builder;->url(Ljava/lang/String;)Lokhttp3/Request$Builder;

    move-result-object v6

    .line 153
    invoke-virtual {v6, p1}, Lokhttp3/Request$Builder;->post(Lokhttp3/RequestBody;)Lokhttp3/Request$Builder;

    move-result-object v6

    .line 154
    const-string v7, "User-Agent"

    const-string v8, "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    invoke-virtual {v6, v7, v8}, Lokhttp3/Request$Builder;->header(Ljava/lang/String;Ljava/lang/String;)Lokhttp3/Request$Builder;

    move-result-object v6

    .line 155
    const-string v7, "Accept"

    const-string v8, "application/json"

    invoke-virtual {v6, v7, v8}, Lokhttp3/Request$Builder;->header(Ljava/lang/String;Ljava/lang/String;)Lokhttp3/Request$Builder;

    move-result-object v6

    .line 156
    invoke-virtual {v6}, Lokhttp3/Request$Builder;->build()Lokhttp3/Request;

    move-result-object v6

    .line 157
    :try_start_0
    invoke-virtual {p2, v6}, Lokhttp3/OkHttpClient;->newCall(Lokhttp3/Request;)Lokhttp3/Call;

    move-result-object v6

    invoke-interface {v6}, Lokhttp3/Call;->execute()Lokhttp3/Response;

    move-result-object v6
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_2

    .line 158
    :try_start_1
    invoke-virtual {v6}, Lokhttp3/Response;->body()Lokhttp3/ResponseBody;

    move-result-object v7

    if-nez v7, :cond_0

    move-object v7, v0

    goto :goto_1

    :cond_0
    invoke-virtual {v6}, Lokhttp3/Response;->body()Lokhttp3/ResponseBody;

    move-result-object v7

    invoke-virtual {v7}, Lokhttp3/ResponseBody;->string()Ljava/lang/String;

    move-result-object v7

    .line 159
    :goto_1
    const-string v8, "CmLogin"

    new-instance v9, Ljava/lang/StringBuilder;

    invoke-direct {v9}, Ljava/lang/StringBuilder;-><init>()V

    const-string v10, "login "

    invoke-virtual {v9, v10}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v9

    invoke-virtual {v9, p0}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v9

    invoke-virtual {v9, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v5

    const-string v9, " -> "

    invoke-virtual {v5, v9}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v5

    invoke-virtual {v6}, Lokhttp3/Response;->code()I

    move-result v9

    invoke-virtual {v5, v9}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object v5

    const-string v9, " "

    invoke-virtual {v5, v9}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v5

    invoke-virtual {v7}, Ljava/lang/String;->length()I

    move-result v9

    const/16 v10, 0xb4

    invoke-static {v10, v9}, Ljava/lang/Math;->min(II)I

    move-result v9

    invoke-virtual {v7, v3, v9}, Ljava/lang/String;->substring(II)Ljava/lang/String;

    move-result-object v9

    invoke-virtual {v5, v9}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v5

    invoke-virtual {v5}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v5

    invoke-static {v8, v5}, Landroid/util/Log;->e(Ljava/lang/String;Ljava/lang/String;)I

    .line 160
    const-string v5, "\u654f\u611f\u64cd\u4f5c"

    invoke-virtual {v7, v5}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v5

    if-nez v5, :cond_5

    const-string v5, "\u7834\u89e3\u7248\u672c"

    invoke-virtual {v7, v5}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v5

    if-eqz v5, :cond_1

    goto :goto_2

    .line 161
    :cond_1
    invoke-static {v7}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->extractToken(Ljava/lang/String;)Ljava/lang/String;

    move-result-object v5

    .line 162
    if-eqz v5, :cond_3

    invoke-virtual {v5}, Ljava/lang/String;->isEmpty()Z

    move-result v7
    :try_end_1
    .catchall {:try_start_1 .. :try_end_1} :catchall_0

    if-nez v7, :cond_3

    .line 163
    if-eqz v6, :cond_2

    :try_start_2
    invoke-virtual {v6}, Lokhttp3/Response;->close()V

    .line 162
    :cond_2
    return-object v5

    .line 163
    :cond_3
    if-eqz v6, :cond_4

    invoke-virtual {v6}, Lokhttp3/Response;->close()V

    .line 165
    :cond_4
    goto :goto_4

    .line 163
    :cond_5
    :goto_2
    if-eqz v6, :cond_6

    invoke-virtual {v6}, Lokhttp3/Response;->close()V
    :try_end_2
    .catchall {:try_start_2 .. :try_end_2} :catchall_2

    .line 160
    :cond_6
    const/4 p0, 0x0

    return-object p0

    .line 157
    :catchall_0
    move-exception v5

    if-eqz v6, :cond_7

    :try_start_3
    invoke-virtual {v6}, Lokhttp3/Response;->close()V
    :try_end_3
    .catchall {:try_start_3 .. :try_end_3} :catchall_1

    goto :goto_3

    :catchall_1
    move-exception v6

    :try_start_4
    invoke-virtual {v5, v6}, Ljava/lang/Throwable;->addSuppressed(Ljava/lang/Throwable;)V

    :cond_7
    :goto_3
    throw v5
    :try_end_4
    .catchall {:try_start_4 .. :try_end_4} :catchall_2

    .line 163
    :catchall_2
    move-exception v5

    .line 150
    :goto_4
    add-int/lit8 v4, v4, 0x1

    goto/16 :goto_0

    .line 167
    :cond_8
    return-object v0
.end method

.method public static ensureLogin(Landroid/content/SharedPreferences;)Ljava/lang/String;
    .locals 1

    .line 76
    sget-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->LOGIN_LOCK:Ljava/util/concurrent/locks/ReentrantLock;

    invoke-virtual {v0}, Ljava/util/concurrent/locks/ReentrantLock;->tryLock()Z

    move-result v0

    if-nez v0, :cond_1

    .line 78
    sget-object p0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    if-eqz p0, :cond_0

    sget-object p0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    goto :goto_0

    :cond_0
    const-string p0, "dfdeef4a3092d1ba1387c52cb3e6d254cea639b9"

    :goto_0
    return-object p0

    .line 81
    :cond_1
    :try_start_0
    invoke-static {p0}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->ensureLoginLocked(Landroid/content/SharedPreferences;)Ljava/lang/String;

    move-result-object p0
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    .line 83
    sget-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->LOGIN_LOCK:Ljava/util/concurrent/locks/ReentrantLock;

    invoke-virtual {v0}, Ljava/util/concurrent/locks/ReentrantLock;->unlock()V

    .line 81
    return-object p0

    .line 83
    :catchall_0
    move-exception p0

    sget-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->LOGIN_LOCK:Ljava/util/concurrent/locks/ReentrantLock;

    invoke-virtual {v0}, Ljava/util/concurrent/locks/ReentrantLock;->unlock()V

    .line 84
    throw p0
.end method

.method private static ensureLoginLocked(Landroid/content/SharedPreferences;)Ljava/lang/String;
    .locals 11

    .line 88
    const-string v0, ""

    if-nez p0, :cond_0

    return-object v0

    .line 89
    :cond_0
    const-string v1, "cm_account"

    invoke-interface {p0, v1, v0}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v1

    .line 90
    const-string v2, "cm_password"

    invoke-interface {p0, v2, v0}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v2

    .line 91
    const/4 v3, 0x0

    const/4 v4, 0x1

    if-eqz v1, :cond_1

    invoke-virtual {v1}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v5

    invoke-virtual {v5}, Ljava/lang/String;->isEmpty()Z

    move-result v5

    if-nez v5, :cond_1

    if-eqz v2, :cond_1

    invoke-virtual {v2}, Ljava/lang/String;->isEmpty()Z

    move-result v5

    if-nez v5, :cond_1

    const/4 v5, 0x1

    goto :goto_0

    :cond_1
    const/4 v5, 0x0

    .line 92
    :goto_0
    if-eqz v5, :cond_2

    new-instance v6, Ljava/lang/StringBuilder;

    invoke-direct {v6}, Ljava/lang/StringBuilder;-><init>()V

    invoke-virtual {v1}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v7

    invoke-virtual {v6, v7}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v6

    const-string v7, ":"

    invoke-virtual {v6, v7}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v6

    invoke-virtual {v6, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v6

    goto :goto_1

    :cond_2
    move-object v6, v0

    .line 93
    :goto_1
    const-string v7, "cm_token_owner"

    invoke-interface {p0, v7, v0}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v8

    .line 94
    const-string v9, "cm_token"

    if-eqz v5, :cond_3

    invoke-virtual {v6, v8}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result v8

    if-nez v8, :cond_3

    .line 96
    const/4 v8, 0x0

    sput-object v8, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    .line 97
    sput-boolean v3, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->tried:Z

    .line 98
    invoke-interface {p0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;

    move-result-object v8

    invoke-interface {v8, v9}, Landroid/content/SharedPreferences$Editor;->remove(Ljava/lang/String;)Landroid/content/SharedPreferences$Editor;

    move-result-object v8

    invoke-interface {v8, v7, v6}, Landroid/content/SharedPreferences$Editor;->putString(Ljava/lang/String;Ljava/lang/String;)Landroid/content/SharedPreferences$Editor;

    move-result-object v8

    invoke-interface {v8}, Landroid/content/SharedPreferences$Editor;->apply()V

    .line 100
    :cond_3
    invoke-static {p0}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->token(Landroid/content/SharedPreferences;)Ljava/lang/String;

    move-result-object v8

    .line 101
    invoke-virtual {v8}, Ljava/lang/String;->isEmpty()Z

    move-result v10

    if-nez v10, :cond_4

    return-object v8

    .line 102
    :cond_4
    if-eqz v5, :cond_b

    sget-boolean v5, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->tried:Z

    if-eqz v5, :cond_5

    goto :goto_3

    .line 103
    :cond_5
    sput-boolean v4, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->tried:Z

    .line 104
    sget-object v5, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->HOSTS:[Ljava/lang/String;

    array-length v5, v5

    invoke-static {v4, v5}, Ljava/lang/Math;->min(II)I

    move-result v4

    .line 105
    nop

    :goto_2
    const-string v5, "dfdeef4a3092d1ba1387c52cb3e6d254cea639b9"

    if-ge v3, v4, :cond_9

    .line 106
    sget-object v8, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->HOSTS:[Ljava/lang/String;

    aget-object v8, v8, v3

    .line 107
    invoke-virtual {v1}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v10

    invoke-static {v8, v10, v2}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->doLogin(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v8

    .line 108
    if-nez v8, :cond_7

    .line 109
    invoke-virtual {v5}, Ljava/lang/String;->isEmpty()Z

    move-result p0

    if-nez p0, :cond_6

    .line 110
    const-string p0, "CmLogin"

    const-string v0, "login throttled, use fallback token"

    invoke-static {p0, v0}, Landroid/util/Log;->e(Ljava/lang/String;Ljava/lang/String;)I

    .line 111
    sput-object v5, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    .line 112
    return-object v5

    .line 114
    :cond_6
    return-object v0

    .line 116
    :cond_7
    invoke-virtual {v8}, Ljava/lang/String;->isEmpty()Z

    move-result v5

    if-nez v5, :cond_8

    .line 117
    sput-object v8, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    .line 118
    invoke-interface {p0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;

    move-result-object p0

    invoke-interface {p0, v9, v8}, Landroid/content/SharedPreferences$Editor;->putString(Ljava/lang/String;Ljava/lang/String;)Landroid/content/SharedPreferences$Editor;

    move-result-object p0

    invoke-interface {p0, v7, v6}, Landroid/content/SharedPreferences$Editor;->putString(Ljava/lang/String;Ljava/lang/String;)Landroid/content/SharedPreferences$Editor;

    move-result-object p0

    invoke-interface {p0}, Landroid/content/SharedPreferences$Editor;->apply()V

    .line 119
    return-object v8

    .line 105
    :cond_8
    add-int/lit8 v3, v3, 0x1

    goto :goto_2

    .line 122
    :cond_9
    invoke-virtual {v5}, Ljava/lang/String;->isEmpty()Z

    move-result p0

    if-nez p0, :cond_a

    .line 123
    sput-object v5, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    .line 124
    return-object v5

    .line 126
    :cond_a
    return-object v0

    .line 102
    :cond_b
    :goto_3
    return-object v0
.end method

.method private static extractToken(Ljava/lang/String;)Ljava/lang/String;
    .locals 3

    .line 171
    const/4 v0, 0x0

    if-nez p0, :cond_0

    return-object v0

    .line 172
    :cond_0
    const-string v1, "\"token\""

    invoke-virtual {p0, v1}, Ljava/lang/String;->indexOf(Ljava/lang/String;)I

    move-result v1

    .line 173
    if-gez v1, :cond_1

    return-object v0

    .line 174
    :cond_1
    const/16 v2, 0x3a

    invoke-virtual {p0, v2, v1}, Ljava/lang/String;->indexOf(II)I

    move-result v1

    .line 175
    if-gez v1, :cond_2

    return-object v0

    .line 176
    :cond_2
    add-int/lit8 v1, v1, 0x1

    const/16 v2, 0x22

    invoke-virtual {p0, v2, v1}, Ljava/lang/String;->indexOf(II)I

    move-result v1

    .line 177
    if-gez v1, :cond_3

    return-object v0

    .line 178
    :cond_3
    add-int/lit8 v1, v1, 0x1

    invoke-virtual {p0, v2, v1}, Ljava/lang/String;->indexOf(II)I

    move-result v2

    .line 179
    if-gez v2, :cond_4

    return-object v0

    .line 180
    :cond_4
    invoke-virtual {p0, v1, v2}, Ljava/lang/String;->substring(II)Ljava/lang/String;

    move-result-object p0

    return-object p0
.end method

.method public static interceptor(Landroid/content/SharedPreferences;)Lokhttp3/Interceptor;
    .locals 1

    .line 71
    new-instance v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin$AuthInterceptor;

    invoke-direct {v0, p0}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin$AuthInterceptor;-><init>(Landroid/content/SharedPreferences;)V

    return-object v0
.end method

.method public static logout(Landroid/content/SharedPreferences;)V
    .locals 1

    .line 130
    const/4 v0, 0x0

    sput-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    .line 131
    const/4 v0, 0x0

    sput-boolean v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->tried:Z

    .line 132
    if-eqz p0, :cond_0

    invoke-interface {p0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;

    move-result-object p0

    const-string v0, "cm_token"

    invoke-interface {p0, v0}, Landroid/content/SharedPreferences$Editor;->remove(Ljava/lang/String;)Landroid/content/SharedPreferences$Editor;

    move-result-object p0

    invoke-interface {p0}, Landroid/content/SharedPreferences$Editor;->apply()V

    .line 133
    :cond_0
    return-void
.end method

.method public static token(Landroid/content/SharedPreferences;)Ljava/lang/String;
    .locals 2

    .line 60
    sget-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    if-eqz v0, :cond_0

    sget-object p0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    return-object p0

    .line 61
    :cond_0
    const-string v0, ""

    if-nez p0, :cond_1

    return-object v0

    .line 62
    :cond_1
    const-string v1, "cm_token"

    invoke-interface {p0, v1, v0}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object p0

    .line 63
    if-eqz p0, :cond_2

    invoke-virtual {p0}, Ljava/lang/String;->isEmpty()Z

    move-result v1

    if-nez v1, :cond_2

    .line 64
    sput-object p0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmLogin;->cached:Ljava/lang/String;

    .line 65
    return-object p0

    .line 67
    :cond_2
    return-object v0
.end method
