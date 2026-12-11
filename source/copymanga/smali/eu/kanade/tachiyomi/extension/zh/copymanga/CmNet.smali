.class public final Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;
.super Ljava/lang/Object;
.source "CmNet.java"


# annotations
.annotation system Ldalvik/annotation/MemberClasses;
    value = {
        Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet$CmDns;,
        Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet$FailoverInterceptor;
    }
.end annotation


# static fields
.field public static final DOMAINS:[Ljava/lang/String;

.field private static final TAG:Ljava/lang/String; = "CmNet"

.field private static volatile current:I


# direct methods
.method static constructor <clinit>()V
    .locals 9

    # 前三条是不触发 210 的节点，后五条是拷贝官方域名（210 时由 bad-body 判定自动跳过）
    .line 32
    const-string v0, "mapi.elfgjfghkk.club"
    const-string v1, "mapi.fgjfghkkcenter.club"
    const-string v2, "mapi.fgjfghkk.club"
    const-string v3, "api.copy202602.com"
    const-string v4, "api.copy4000.com"
    const-string v5, "api.copy5000.com"
    const-string v6, "api.copy2000.online"
    const-string v7, "api.copy-manga.com"

    filled-new-array/range {v0 .. v7}, [Ljava/lang/String;

    move-result-object v0

    sput-object v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->DOMAINS:[Ljava/lang/String;

    .line 40
    const/4 v0, 0x0

    sput v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->current:I

    return-void
.end method

.method private constructor <init>()V
    .locals 0

    .line 42
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    .line 43
    return-void
.end method

.method static synthetic access$000(Ljava/lang/String;Ljava/lang/String;)Ljava/util/List;
    .locals 0
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/io/IOException;
        }
    .end annotation

    .line 27
    invoke-static {p0, p1}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->udpQuery(Ljava/lang/String;Ljava/lang/String;)Ljava/util/List;

    move-result-object p0

    return-object p0
.end method

.method static synthetic access$100()I
    .locals 1

    .line 27
    sget v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->current:I

    return v0
.end method

.method static synthetic access$102(I)I
    .locals 0

    .line 27
    sput p0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->current:I

    return p0
.end method

.method private static buildQuery(Ljava/lang/String;)[B
    .locals 8
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/io/IOException;
        }
    .end annotation

    .line 93
    new-instance v0, Ljava/io/ByteArrayOutputStream;

    invoke-direct {v0}, Ljava/io/ByteArrayOutputStream;-><init>()V

    .line 94
    new-instance v1, Ljava/io/DataOutputStream;

    invoke-direct {v1, v0}, Ljava/io/DataOutputStream;-><init>(Ljava/io/OutputStream;)V

    .line 95
    const/16 v2, 0x1234

    invoke-virtual {v1, v2}, Ljava/io/DataOutputStream;->writeShort(I)V

    .line 96
    const/16 v2, 0x100

    invoke-virtual {v1, v2}, Ljava/io/DataOutputStream;->writeShort(I)V

    .line 97
    const/4 v2, 0x1

    invoke-virtual {v1, v2}, Ljava/io/DataOutputStream;->writeShort(I)V

    .line 98
    const/4 v3, 0x0

    invoke-virtual {v1, v3}, Ljava/io/DataOutputStream;->writeShort(I)V

    .line 99
    invoke-virtual {v1, v3}, Ljava/io/DataOutputStream;->writeShort(I)V

    .line 100
    invoke-virtual {v1, v3}, Ljava/io/DataOutputStream;->writeShort(I)V

    .line 101
    const-string v4, "\\."

    invoke-virtual {p0, v4}, Ljava/lang/String;->split(Ljava/lang/String;)[Ljava/lang/String;

    move-result-object p0

    array-length v4, p0

    const/4 v5, 0x0

    :goto_0
    if-ge v5, v4, :cond_0

    aget-object v6, p0, v5

    .line 102
    const-string v7, "US-ASCII"

    invoke-virtual {v6, v7}, Ljava/lang/String;->getBytes(Ljava/lang/String;)[B

    move-result-object v6

    .line 103
    array-length v7, v6

    invoke-virtual {v1, v7}, Ljava/io/DataOutputStream;->writeByte(I)V

    .line 104
    invoke-virtual {v1, v6}, Ljava/io/DataOutputStream;->write([B)V

    .line 101
    add-int/lit8 v5, v5, 0x1

    goto :goto_0

    .line 106
    :cond_0
    invoke-virtual {v1, v3}, Ljava/io/DataOutputStream;->writeByte(I)V

    .line 107
    invoke-virtual {v1, v2}, Ljava/io/DataOutputStream;->writeShort(I)V

    .line 108
    invoke-virtual {v1, v2}, Ljava/io/DataOutputStream;->writeShort(I)V

    .line 109
    invoke-virtual {v1}, Ljava/io/DataOutputStream;->flush()V

    .line 110
    invoke-virtual {v0}, Ljava/io/ByteArrayOutputStream;->toByteArray()[B

    move-result-object p0

    return-object p0
.end method

.method public static dns()Lokhttp3/Dns;
    .locals 1

    .line 46
    new-instance v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet$CmDns;

    invoke-direct {v0}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet$CmDns;-><init>()V

    return-object v0
.end method

.method public static failover()Lokhttp3/Interceptor;
    .locals 1

    .line 50
    new-instance v0, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet$FailoverInterceptor;

    invoke-direct {v0}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet$FailoverInterceptor;-><init>()V

    return-object v0
.end method

.method private static parseAnswers([BI)Ljava/util/List;
    .locals 5
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "([BI)",
            "Ljava/util/List<",
            "Ljava/net/InetAddress;",
            ">;"
        }
    .end annotation

    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/io/IOException;
        }
    .end annotation

    .line 114
    new-instance v0, Ljava/util/ArrayList;

    invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V

    .line 115
    new-instance v1, Ljava/io/DataInputStream;

    new-instance v2, Ljava/io/ByteArrayInputStream;

    const/4 v3, 0x0

    invoke-direct {v2, p0, v3, p1}, Ljava/io/ByteArrayInputStream;-><init>([BII)V

    invoke-direct {v1, v2}, Ljava/io/DataInputStream;-><init>(Ljava/io/InputStream;)V

    .line 116
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readShort()S

    .line 117
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readShort()S

    .line 118
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readUnsignedShort()I

    move-result p0

    .line 119
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readUnsignedShort()I

    move-result p1

    .line 120
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readShort()S

    .line 121
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readShort()S

    .line 122
    const/4 v2, 0x0

    :goto_0
    if-ge v2, p0, :cond_0

    invoke-static {v1}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->skipName(Ljava/io/DataInputStream;)V

    add-int/lit8 v2, v2, 0x1

    goto :goto_0

    .line 124
    :cond_0
    nop

    :goto_1
    if-ge v3, p1, :cond_2

    .line 125
    invoke-static {v1}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->skipName(Ljava/io/DataInputStream;)V

    .line 126
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readUnsignedShort()I

    move-result p0

    .line 127
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readUnsignedShort()I

    .line 128
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readInt()I

    .line 129
    invoke-virtual {v1}, Ljava/io/DataInputStream;->readUnsignedShort()I

    move-result v2

    .line 130
    const/4 v4, 0x1

    if-ne p0, v4, :cond_1

    const/4 p0, 0x4

    if-ne v2, p0, :cond_1

    .line 131
    new-array p0, p0, [B

    .line 132
    invoke-virtual {v1, p0}, Ljava/io/DataInputStream;->readFully([B)V

    .line 133
    invoke-static {p0}, Ljava/net/InetAddress;->getByAddress([B)Ljava/net/InetAddress;

    move-result-object p0

    invoke-interface {v0, p0}, Ljava/util/List;->add(Ljava/lang/Object;)Z

    .line 134
    goto :goto_2

    .line 135
    :cond_1
    invoke-virtual {v1, v2}, Ljava/io/DataInputStream;->skipBytes(I)I

    .line 124
    :goto_2
    add-int/lit8 v3, v3, 0x1

    goto :goto_1

    .line 138
    :cond_2
    return-object v0
.end method

.method private static skipName(Ljava/io/DataInputStream;)V
    .locals 3
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/io/IOException;
        }
    .end annotation

    .line 143
    nop

    :goto_0
    invoke-virtual {p0}, Ljava/io/DataInputStream;->readUnsignedByte()I

    move-result v0

    .line 144
    if-nez v0, :cond_0

    return-void

    .line 145
    :cond_0
    and-int/lit16 v1, v0, 0xc0

    const/16 v2, 0xc0

    if-ne v1, v2, :cond_1

    .line 146
    invoke-virtual {p0}, Ljava/io/DataInputStream;->readUnsignedByte()I

    .line 147
    return-void

    .line 149
    :cond_1
    invoke-virtual {p0, v0}, Ljava/io/DataInputStream;->skipBytes(I)I

    .line 150
    goto :goto_0
.end method

.method private static udpQuery(Ljava/lang/String;Ljava/lang/String;)Ljava/util/List;
    .locals 4
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "(",
            "Ljava/lang/String;",
            "Ljava/lang/String;",
            ")",
            "Ljava/util/List<",
            "Ljava/net/InetAddress;",
            ">;"
        }
    .end annotation

    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/io/IOException;
        }
    .end annotation

    .line 78
    invoke-static {p0}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->buildQuery(Ljava/lang/String;)[B

    move-result-object p0

    .line 79
    new-instance v0, Ljava/net/DatagramSocket;

    invoke-direct {v0}, Ljava/net/DatagramSocket;-><init>()V

    .line 81
    const/16 v1, 0xbb8

    :try_start_0
    invoke-virtual {v0, v1}, Ljava/net/DatagramSocket;->setSoTimeout(I)V

    .line 82
    new-instance v1, Ljava/net/DatagramPacket;

    array-length v2, p0

    invoke-static {p1}, Ljava/net/InetAddress;->getByName(Ljava/lang/String;)Ljava/net/InetAddress;

    move-result-object p1

    const/16 v3, 0x35

    invoke-direct {v1, p0, v2, p1, v3}, Ljava/net/DatagramPacket;-><init>([BILjava/net/InetAddress;I)V

    invoke-virtual {v0, v1}, Ljava/net/DatagramSocket;->send(Ljava/net/DatagramPacket;)V

    .line 83
    const/16 p0, 0x400

    new-array p1, p0, [B

    .line 84
    new-instance v1, Ljava/net/DatagramPacket;

    invoke-direct {v1, p1, p0}, Ljava/net/DatagramPacket;-><init>([BI)V

    .line 85
    invoke-virtual {v0, v1}, Ljava/net/DatagramSocket;->receive(Ljava/net/DatagramPacket;)V

    .line 86
    invoke-virtual {v1}, Ljava/net/DatagramPacket;->getLength()I

    move-result p0

    invoke-static {p1, p0}, Leu/kanade/tachiyomi/extension/zh/copymanga/CmNet;->parseAnswers([BI)Ljava/util/List;

    move-result-object p0
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    .line 88
    invoke-virtual {v0}, Ljava/net/DatagramSocket;->close()V

    .line 86
    return-object p0

    .line 88
    :catchall_0
    move-exception p0

    invoke-virtual {v0}, Ljava/net/DatagramSocket;->close()V

    .line 89
    throw p0
.end method
