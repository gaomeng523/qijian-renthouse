-- ============================================================
-- 本地环境 第 4 步：导入 Nacos 配置中心数据（本地版，纯 ASCII 注释防 Windows GBK 编码解析异常）
--   命名空间：renthousejava-dev（对应 RUN_ENV=dev）
--   MySQL  : 127.0.0.1:3307  root / __DB_PASSWORD__
--   Redis  : 127.0.0.1:6379  无密码
--   RabbitMQ: 127.0.0.1:5672 guest / guest
-- 可重复执行：会先删除 renthousejava-dev 命名空间下的旧配置
-- ============================================================
SET NAMES utf8mb4;
USE `renthousejava_nacos_dev`;

DELETE FROM config_info WHERE tenant_id = 'renthousejava-dev';
DELETE FROM tenant_info WHERE tenant_id = 'renthousejava-dev';

INSERT INTO tenant_info (kp, tenant_id, tenant_name, tenant_desc, create_source, gmt_create, gmt_modified) VALUES
    ('1', 'renthousejava-dev', 'renthousejava-dev', 'local-dev', 'nacos', unix_timestamp() * 1000, unix_timestamp() * 1000);

INSERT INTO config_info (data_id, group_id, content, md5, gmt_create, gmt_modified, src_user, src_ip, app_name, tenant_id, c_desc, `type`, encrypted_data_key) VALUES

-- ---------------- share-common ----------------
('share-common-dev.yaml', 'DEFAULT_GROUP', 'feign:
  okhttp:
    enabled: true
  httpclient:
    enabled: false
  client:
    config:
      default:
        connectTimeout: 10000
        readTimeout: 10000
  compression:
    request:
      enabled: true
    response:
      enabled: true', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'common', 'yaml', ''),

-- ---------------- share-redis ----------------
('share-redis-dev.yaml', 'DEFAULT_GROUP', 'spring:
  cache:
    type: redis
  data:
    redis:
      host: 127.0.0.1
      port: 6379', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'redis', 'yaml', ''),

-- ---------------- share-mysql ----------------
('share-mysql-dev.yaml', 'DEFAULT_GROUP', 'spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3307/renthousejava_dev?useSSL=false&allowPublicKeyRetrieval=true&autoReconnect=true&characterEncoding=utf8&zeroDateTimeBehavior=convertToNull&serverTimezone=GMT%2B8
    driver-class-name: com.mysql.cj.jdbc.Driver
    username: root
    password: __DB_PASSWORD__
    type: com.zaxxer.hikari.HikariDataSource
    hikari:
      pool-name: HikariCP
      minimum-idle: 5
      idle-timeout: 600000
      maximum-pool-size: 10
      auto-commit: true
      max-lifetime: 1800000
      connection-timeout: 30000
      connection-test-query: SELECT 1
mybatis-plus:
    typeAliasesPackage: com.meng.**.domain
    mapperLocations: classpath*:mapper/**.xml
    configuration:
      log-impl: org.apache.ibatis.logging.stdout.StdOutImpl', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'mysql', 'yaml', ''),

-- ---------------- share-rabbitmq ----------------
('share-rabbitmq-dev.yaml', 'DEFAULT_GROUP', 'spring:
  rabbitmq:
    host: 127.0.0.1
    port: 5672
    virtual-host: /
    username: guest
    password: guest', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'rabbitmq', 'yaml', ''),

-- ---------------- share-caffeine ----------------
('share-caffeine-dev.yaml', 'DEFAULT_GROUP', 'caffeine:
  build:
    initial-capacity: 128
    maximum-size: 1024
    expire: 60', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'caffeine', 'yaml', ''),

-- ---------------- share-map ----------------
('share-map-dev.yaml', 'DEFAULT_GROUP', 'map:
  type: qqmap
  enabled: false
  regionenabled: false

qqmap:
  key: your-qqmap-key
  apiServer: https://apis.map.qq.com', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'map', 'yaml', ''),

-- ---------------- share-sms ----------------
('share-sms-dev.yaml', 'DEFAULT_GROUP', 'sms:
  send-message: false
  send-limit: 10
  mock-phones: 13800000000,13800000001,13800000002
  code-expiration: 5
  sing-name: "local"
  aliyun:
    accessKeyId: your-ak
    accessKeySecret: your-sk
    endpoint: dysmsapi.aliyuncs.com
    templateCode: your-template', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'sms', 'yaml', ''),

-- ---------------- meng-ai ----------------
('meng-ai-dev.yaml', 'DEFAULT_GROUP', 'server:
  port: 18088
mybatis-plus:
  configuration:
    log-impl: org.apache.ibatis.logging.nologging.NoLoggingImpl
ai:
  billing:
    input-per-million: 0.8
    output-per-million: 2
    embedding-per-million: 0.5
    rerank-per-million: 0.8
  dashscope:
    api-key: ${DASHSCOPE_API_KEY:}
    base-url: https://dashscope.aliyuncs.com/compatible-mode/v1
    chat-model: qwen-plus
    embedding-model: text-embedding-v3
    dimensions: 1024
    rerank-model: gte-rerank-v2
    rerank-url: https://dashscope.aliyuncs.com/api/v1/services/rerank/text-rerank/text-rerank
  qdrant:
    host: 127.0.0.1
    grpc-port: 6334
    rest-port: 6333
    houses: renthouse_houses
    knowledge: renthouse_knowledge', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'ai', 'yaml', ''),

-- ---------------- meng-gateway ----------------
('meng-gateway-dev.yaml', 'DEFAULT_GROUP', 'spring:
  cloud:
    gateway:
      discovery:
        locator:
          lowerCaseServiceId: true
          enabled: true
      routes:
        - id: meng-mstemplate
          uri: lb://meng-mstemplate
          predicates:
            - Path=/mstemplate/**
          filters:
            - StripPrefix=1
        - id: meng-portal
          uri: lb://meng-portal
          predicates:
            - Path=/portal/**
          filters:
            - StripPrefix=1
        - id: meng-admin
          uri: lb://meng-admin
          predicates:
            - Path=/admin/**
          filters:
            - StripPrefix=1
        - id: meng-house
          uri: lb://meng-house
          predicates:
            - Path=/house/**
          filters:
            - StripPrefix=1
        - id: meng-chat-ws
          uri: lb:ws://meng-chat
          predicates:
            - Path=/chat/ws/**
          filters:
            - StripPrefix=1
        - id: meng-chat
          uri: lb://meng-chat
          predicates:
            - Path=/chat/**
          filters:
            - StripPrefix=1
        - id: deny-agent-internal
          order: -100
          uri: no://op
          predicates:
            - Path=/order/internal/agent/**,/meng-order/internal/agent/**,/house/internal/**,/meng-house/internal/**,/chat/internal/**,/meng-chat/internal/**
          filters:
            - SetStatus=404
        - id: meng-order
          uri: lb://meng-order
          predicates:
            - Path=/order/**
          filters:
            - StripPrefix=1
        - id: meng-ai
          uri: lb://meng-ai
          predicates:
            - Path=/ai/**
          filters:
            - StripPrefix=1
          metadata:
            response-timeout: 180000
        - id: meng-file
          uri: lb://meng-file
          predicates:
            - Path=/file/**
          filters:
            - StripPrefix=1
          metadata:
            response-timeout: 300000
            connect-timeout: 300000

security:
  ignore:
    whites:
      - /admin/logout
      - /admin/register
      - /admin/codeLogin
      - /**/login/**
      - /**/send_code/**
      - /**/nologin/**
      - /**/ws/**
      - /**/test/**', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'gateway', 'yaml', ''),

-- ---------------- meng-admin ----------------
('meng-admin-dev.yaml', 'DEFAULT_GROUP', 'appuser:
  info:
    defaultAvatar: https://example.com/default-avatar.png', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'admin', 'yaml', ''),

-- ---------------- meng-portal ----------------
('meng-portal-dev.yaml', 'DEFAULT_GROUP', 'wx:
  applet:
    app-id: your-app-id
    app-secret: your-app-secret', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'portal', 'yaml', ''),

-- ---------------- meng-file ----------------
('meng-file-dev.yaml', 'DEFAULT_GROUP', 'storage:
  type: oss

oss:
  internal: ${FILE_UPLOAD_INTERNAL:false}
  endpoint: oss-cn-chengdu.aliyuncs.com
  intEndpoint: oss-cn-chengdu-internal.aliyuncs.com
  region: cn-chengdu
  accessKeyId: your-ak
  accessKeySecret: your-sk
  bucketName: your-bucket
  presignedUrlExpireInMinutes: 60
  pathPrefix: your-prefix/
  expre: 600
  minLen: 0
  maxLen: 1073741824

spring:
  servlet:
    multipart:
      max-file-size: 50MB
      max-request-size: 50MB', '', now(), now(), 'nacos', '127.0.0.1', '', 'renthousejava-dev', 'file', 'yaml', '');

UPDATE config_info SET md5 = MD5(content) WHERE tenant_id = 'renthousejava-dev';

COMMIT;
