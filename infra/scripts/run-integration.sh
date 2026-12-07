#!/usr/bin/env bash
#
# run-integration.sh — 集成测试完整生命周期（Config as Environment）
#
# 架构：base.yaml（单实例）+ override.yaml（集群）+ env（场景变量）
#   三场景切换：--env .env / --env .env.staging / --env custom.env
#
# 用法：
#   自动（查两个 YAML 决定 profile + override + .env）：
#     ./infra/scripts/run-integration.sh --module SpringBoot-Redis-Bloom
#     ./infra/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Zookeeper-Curator
#
#   指定 env 切换场景：
#     ./infra/scripts/run-integration.sh --module SpringBoot-Mybatis-Explain --env .env.staging
#
#   手动指定 profile：
#     ./infra/scripts/run-integration.sh --profile redis
#     ./infra/scripts/run-integration.sh --override redis-cluster --profile redis
#
# 所有中间件端口、密码、镜像版本均从 .env 读取，不再硬编码

set -euo pipefail

# ── 路径配置 ──
PROJECT_ROOT=$(cd "$(dirname "$0")/../.." && pwd)
COMPOSE_DIR="${PROJECT_ROOT}/infra/compose"
CONFIG_DIR="${PROJECT_ROOT}/infra/config"
INIT_DIR="${PROJECT_ROOT}/infra/middleware/mysql/init"
INIT_DIR_PG="${PROJECT_ROOT}/infra/middleware/postgres/init"
BASE_FILE="infra/compose/base.yaml"
PROFILES_FILE="infra/config/module-profiles.yaml"
CLUSTER_FILE="infra/config/cluster-scenarios.yaml"

# ── 解析参数 ──
MODULE_NAME=""
PROFILES=()
OVERRIDE=""
ENV_FILE=""
DB_TYPE="mysql"   # 默认 mysql，向后兼容；--db postgres 切换到 PostgreSQL

while [ $# -gt 0 ]; do
  case "$1" in
    --module)   MODULE_NAME="$2"; shift 2 ;;
    --profile)  PROFILES+=("$2"); shift 2 ;;
    --override) OVERRIDE="$2"; shift 2 ;;
    --env)      ENV_FILE="$2"; shift 2 ;;
    --db)       DB_TYPE="$2"; shift 2 ;;
    -h|--help)
      cat <<EOF
用法: $(basename "$0") [选项]

选项:
  --module <模块名>     自动匹配 module-profiles.yaml + cluster-scenarios.yaml
  --profile <profile>   手动指定中间件（可重复）: mysql / postgres / redis / zookeeper / all
  --override <name>     手动指定集群 override: redis-cluster / redis-sentinel / zk-cluster
  --env <file>          指定 env 文件: .env（test-e2e，默认）或 .env.staging（准生产）
  --db <mysql|postgres> 数据源类型（默认 mysql；postgres 自动把 mysql profile 替换成 postgres）
  -h, --help            显示帮助

示例:
  $(basename "$0") --module SpringBoot-Redis-Bloom
  $(basename "$0") --module SpringBoot-Mybatis-Explain --db postgres
  $(basename "$0") --module SpringBoot-Distributed-Lock-Zookeeper-Curator
  $(basename "$0") --module SpringBoot-Mybatis-Explain --env .env.staging
  $(basename "$0") --profile redis
EOF
      exit 0 ;;
    *) shift ;;
  esac
done

# ── 加载 .env 变量（Config as Environment 核心） ──
# 默认读 infra/config/.env；--env 参数可切换
if [ -z "${ENV_FILE}" ]; then
  ENV_FILE=".env"
fi
ENV_PATH="${CONFIG_DIR}/${ENV_FILE}"

if [ ! -f "${ENV_PATH}" ]; then
  echo "⚠️  env 文件不存在: ${ENV_PATH}，尝试从 .env.example 创建"
  if [ -f "${CONFIG_DIR}/.env.example" ]; then
    cp "${CONFIG_DIR}/.env.example" "${ENV_PATH}"
    echo "   已从 .env.example 拷贝，请根据场景修改变量值"
  else
    echo "❌ .env.example 也不存在，无法继续"
    exit 1
  fi
fi

# 读取 env 文件（set -a 让变量自动 export，compose 和 mvn 都能读到）
set -a
# shellcheck disable=SC1091
source "${ENV_PATH}"
set +a

echo "📎  env 文件: ${ENV_PATH} (SCENE=${SCENE:-test})"

# ── Step 1: 读 module-profiles.yaml → 基础 profile ──
if [ -n "${MODULE_NAME}" ] && [ ${#PROFILES[@]} -eq 0 ]; then
  PROFILE_STR=$(grep -E "^[[:space:]]*${MODULE_NAME}:" "${PROJECT_ROOT}/${PROFILES_FILE}" 2>/dev/null \
    | head -1 | sed 's/.*:[[:space:]]*//')
  if [ -n "${PROFILE_STR}" ]; then
    PROFILES=(${PROFILE_STR})
    echo "📋  profile 映射: ${MODULE_NAME} → ${PROFILES[*]}"
  else
    echo "⚠️  module-profiles.yaml 未找到 ${MODULE_NAME}，默认起 all"
    PROFILES=(all)
  fi
elif [ ${#PROFILES[@]} -eq 0 ]; then
  echo "⚠️  未指定 --module 或 --profile，默认起 all"
  PROFILES=(all)
fi

# ── --db postgres → profile 内部替换（module-profiles.yaml 匹配完才替换） ──
# mysql → postgres；all → postgres（纯 PG 场景）
# 如果 module-profiles.yaml 匹配到 redis-only，--db postgres 不自动加 postgres
#   —— 显式要多中间件用 --profile postgres redis
if [ "${DB_TYPE}" = "postgres" ]; then
  for i in "${!PROFILES[@]}"; do
    case "${PROFILES[$i]}" in
      mysql) PROFILES[$i]="postgres" ;;
      all)   PROFILES[$i]="postgres" ;;
    esac
  done
  echo "🗄️  DB_TYPE=postgres → profiles 替换完成: ${PROFILES[*]}"
else
  echo "🗄️  DB_TYPE=mysql（默认，向后兼容）"
fi

# ── ⚡ Value 变量定义（必须在 cluster-scenarios awk 读取之前） ──
# cluster-scenarios.yaml 里的 ${VAR_NAME} 占位符需要这些值来替换
MYSQL_PASSWORD="${MYSQL_PASSWORD:-${MYSQL_ROOT_PASSWORD:-root}}"
MYSQL_PORT_VALUE="${MYSQL_PORT_VALUE:-${MYSQL_PORT:-3307}}"
MYSQL_HOST_VALUE="${MYSQL_HOST_VALUE:-${MYSQL_HOST:-127.0.0.1}}"
REDIS_PORT_VALUE="${REDIS_PORT_VALUE:-${REDIS_PORT:-6380}}"
REDIS_PASSWORD_VALUE="${REDIS_PASSWORD:-${REDIS_PASSWORD:-}}"
REDIS_HOST_VALUE="${REDIS_HOST_VALUE:-${REDIS_HOST:-127.0.0.1}}"
ZK_PORT_VALUE="${ZK_PORT_VALUE:-${ZK_PORT:-2182}}"
ZK_HOST_VALUE="${ZK_HOST_VALUE:-${ZK_HOST:-127.0.0.1}}"
ZK_NODES_VALUE="${ZK_NODES_VALUE:-${ZK_NODES:-127.0.0.1:${ZK_PORT_VALUE}}}"
ZK_CURATOR_CONNECT_STRING_VALUE="${ZK_CURATOR_CONNECT_STRING_VALUE:-${ZK_CURATOR_CONNECT_STRING:-$ZK_NODES_VALUE}}"
REDIS_SENTINEL_NODES_VALUE="${REDIS_SENTINEL_NODES_VALUE:-${REDIS_SENTINEL_NODES:-127.0.0.1:26380,127.0.0.1:26381,127.0.0.1:26382}}"
PG_PORT_VALUE="${PG_PORT_VALUE:-${PG_PORT:-5433}}"
PG_PASSWORD_VALUE="${PG_PASSWORD_VALUE:-${PG_PASSWORD:-root}}"
PG_HOST_VALUE="${PG_HOST_VALUE:-${PG_HOST:-127.0.0.1}}"

# ── Step 2: 读 cluster-scenarios.yaml → override + mvn_override ──
CLUSTER_MVN_ARGS=""

if [ -z "${OVERRIDE}" ] && [ -n "${MODULE_NAME}" ]; then
  # 读 override 值
  OVERRIDE=$(awk -v m="${MODULE_NAME}" '
    /^[[:space:]]*'"${MODULE_NAME}"':[[:space:]]*$/ { found=1; next }
    found && /^[[:space:]]+override:[[:space:]]+/ {
      sub(/.*:[[:space:]]+/, ""); gsub(/["'"'"']/, ""); print; exit
    }
    found && /^[[:space:]]*[A-Za-z]/ { exit }
  ' "${PROJECT_ROOT}/${CLUSTER_FILE}" 2>/dev/null || true)

  if [ -n "${OVERRIDE}" ]; then
    echo "🗂️  cluster override: ${MODULE_NAME} → ${OVERRIDE}"
    # 读 mvn_override 下所有 key: value
    CLUSTER_MVN_ARGS=$(awk -v m="${MODULE_NAME}" '
      BEGIN { in_module=0; in_mvn=0 }
      /^[[:space:]]*'"${MODULE_NAME}"':[[:space:]]*$/ { in_module=1; in_mvn=0; next }
      in_module && /^[[:space:]]*[A-Za-z]/ { in_module=0; exit }
      in_module && /^[[:space:]]+mvn_override:[[:space:]]*$/ { in_mvn=1; next }
      in_module && in_mvn && /^[[:space:]]+[a-zA-Z]/ {
        key=$1; val=$0; sub(/^[[:space:]]*[^:]+:[[:space:]]*/, "", val);
        gsub(/["'"'"']/, "", val);
        printf "-D%s=%s ", key, val;
      }
    ' "${PROJECT_ROOT}/${CLUSTER_FILE}" 2>/dev/null || true)

    # ── 替换 ${VAR_NAME} 占位符为实际 env 值 ──
    # YAML 里写 "${ZK_NODES}" → awk 剥引号后变成字面量 → shell 手动替换
    # （避免 bash eval / envsubst 依赖问题）
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{ZK_NODES\}/$ZK_NODES_VALUE}"
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{ZK_CURATOR_CONNECT_STRING\}/$ZK_CURATOR_CONNECT_STRING_VALUE}"
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{REDIS_HOST\}/$REDIS_HOST_VALUE}"
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{REDIS_PORT\}/$REDIS_PORT_VALUE}"
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{REDIS_SENTINEL_NODES\}/$REDIS_SENTINEL_NODES_VALUE}"
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{MYSQL_HOST\}/$MYSQL_HOST_VALUE}"
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{MYSQL_PORT\}/$MYSQL_PORT_VALUE}"
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{PG_HOST\}/$PG_HOST_VALUE}"
    CLUSTER_MVN_ARGS="${CLUSTER_MVN_ARGS//\$\{PG_PORT\}/$PG_PORT_VALUE}"
  fi
fi

# ── PROJECT_NAME（从 env 读） ──
PROJECT_NAME="${COMPOSE_PROJECT_NAME:-example-test}-$(date +%s)"

# ── REPORTS_ROOT（从 env 读） ──
REPORTS_ROOT="${REPORTS_ROOT:-/home/workspace/reports}"
REPORTS_DIR="${REPORTS_ROOT}/$(basename "${PROJECT_ROOT}")"
REPORT_TS=$(date +%Y%m%d_%H%M%S)

# ── 构建 compose 命令（加 --env-file） ──
PROFILE_ARGS=""
for p in "${PROFILES[@]}"; do
  PROFILE_ARGS+=" --profile ${p}"
done

COMPOSE_FILES="--env-file ${ENV_PATH} -f ${PROJECT_ROOT}/${BASE_FILE}"
if [ -n "${OVERRIDE}" ]; then
  OVERRIDE_FILE="${COMPOSE_DIR}/${OVERRIDE}.yaml"
  if [ -f "${OVERRIDE_FILE}" ]; then
    COMPOSE_FILES+=" -f ${OVERRIDE_FILE}"
    echo "📎  compose: base.yaml + ${OVERRIDE}.yaml"
  else
    echo "❌ override 文件不存在: ${OVERRIDE_FILE}"
    exit 1
  fi
fi

COMPOSE="docker compose${PROFILE_ARGS} ${COMPOSE_FILES} -p ${PROJECT_NAME}"

echo "═══════════════════════════════════════════════════════════════════"
echo "  🚀  code-example 集成测试 SOP"
echo "  PROJECT_NAME: ${PROJECT_NAME}"
echo "  profiles:      ${PROFILES[*]}"
[ -n "${OVERRIDE}" ] && echo "  override:      ${OVERRIDE}.yaml"
echo "  📦  reports:    ${REPORTS_DIR}"
echo "═══════════════════════════════════════════════════════════════════"

# Step 1/5: 起栈
echo ""
echo "▶ Step 1/5: 起中间件栈"
cd "${PROJECT_ROOT}"
${COMPOSE} up -d 2>&1 | tail -10

# Step 2/5: 等待健康检查
echo ""
echo "▶ Step 2/5: 等待中间件健康检查..."
MAX_WAIT=120
ELAPSED=0
READY=true
while [ ${ELAPSED} -lt ${MAX_WAIT} ]; do
  READY=true
  for container in $(${COMPOSE} ps -q 2>/dev/null); do
    STATUS=$(docker inspect --format='{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' ${container} 2>/dev/null)
    if [ "${STATUS}" != "healthy" ] && [ "${STATUS}" != "running" ]; then
      READY=false
      break
    fi
  done
  if ${READY}; then
    echo "   ✅ 所有中间件就绪 (耗时 ${ELAPSED}s)"
    break
  fi
  sleep 2; ELAPSED=$((ELAPSED + 2))
done

if ! ${READY}; then
  echo "   ❌ 超时！清理残留栈"
  ${COMPOSE} down -v 2>&1
  exit 1
fi

# Step 2.5/5: DB init SQL（按模块最小化 — 只建当前模块需要的库表）
#   mysql: mysql/init/${MYSQL_DB}.sql → docker exec mysql mysql -uroot -p...
#   pg:    postgres/init/${PG_DB}.sql → docker exec postgres psql -U postgres -d ${PG_DB} -f ...

# ── 2.5a MySQL init（向后兼容，DB_TYPE=mysql） ──
if echo "${PROFILES[@]}" | grep -qE 'postgres'; then
  # ── PG init ──
  echo ""
  echo "▶ Step 2.5/5: PostgreSQL init SQL — 建库建表"
  PG_CNT=$(${COMPOSE} ps -q 2>/dev/null | xargs -I{} docker inspect --format='{{.Name}}' {} 2>/dev/null | grep -i postgres | head -1)
  if [ -n "${PG_CNT}" ]; then
    # 决定数据库名（复用 MYSQL_DB 映射表，PG_DB 变量可覆盖）
    PG_DB="${PG_DB:-${MYSQL_DB:-}}"
    if [ -z "${PG_DB}" ] && [ -n "${MODULE_NAME}" ]; then
      case "${MODULE_NAME}" in
        SpringBoot-Distributed-Lock-Mysql)    PG_DB="springboot_distributed_lock_mysql" ;;
        SpringBoot-Redis-Cache-Breakdown)     PG_DB="springboot_redis_cache_breakdown" ;;
        SpringBoot-Dynamic-Data-Source)       PG_DB="springboot_dynamic_data_source" ;;
        SpringBoot-Mybatis-Audit)             PG_DB="springboot_mybatis_audit" ;;
        SpringBoot-Mybatis-Batch)              PG_DB="springboot_mybatis_batch" ;;
        SpringBoot-Mybatis-Explain)            PG_DB="springboot_mybatis_explain" ;;
        SpringBoot-Mybatis-Snowflake)          PG_DB="springboot_mybatis_snowflake" ;;
        SpringBoot-Mysql-Redis)                PG_DB="springboot_mysql_redis" ;;
        SpringBoot-Test-Mock)                  PG_DB="springboot_test_mock" ;;
        SpringBoot-Transaction)                 PG_DB="springboot_transaction" ;;
        *)                                     PG_DB="springboot_distributed_lock_mysql" ;;
      esac
    fi
    PG_DB=""
    [ -n "${MODULE_NAME}" ] && echo "   🗄️  PG_DB=${PG_DB}"

    # CREATE DATABASE 独立于 SQL（PG init SQL 只建表，不含 CREATE DATABASE）
    echo "   📌 CREATE DATABASE: ${PG_DB}"
    docker exec "${PG_CNT#/}" psql -U postgres -c \
      "SELECT 1 FROM pg_database WHERE datname='${PG_DB}'" 2>/dev/null | grep -q 1 \
      || docker exec "${PG_CNT#/}" psql -U postgres -c "CREATE DATABASE ${PG_DB}" 2>&1

    # 执行 init SQL（如果存在）
    PG_SQL="${INIT_DIR_PG}/${PG_DB}.sql"
    if [ -f "${PG_SQL}" ]; then
      docker exec -i "${PG_CNT#/}" psql -U postgres -d "${PG_DB}" -f /dev/stdin < "${PG_SQL}" 2>&1 || true
      echo "   ✅ PG init done (${PG_SQL})"
    else
      echo "   ⚠️  未找到 ${PG_SQL}，跳过 PG init"
    fi
  else
    echo "   ⚠️  没找到 PostgreSQL 容器，跳过 init"
  fi
elif echo "${PROFILES[@]}" | grep -qE '(mysql|all)'; then
  # ── MySQL init（原逻辑不变） ──
  echo ""
  echo "▶ Step 2.5/5: MySQL init SQL — 建库建表"
  MYSQL_CNT=$(${COMPOSE} ps -q 2>/dev/null | xargs -I{} docker inspect --format='{{.Name}}' {} 2>/dev/null | grep -i mysql | head -1)
  if [ -n "${MYSQL_CNT}" ]; then
    if [ -n "${MYSQL_DB:-}" ] && [ -f "${INIT_DIR}/${MYSQL_DB}.sql" ]; then
      SQL_LIST=("${INIT_DIR}/${MYSQL_DB}.sql")
      echo "   📌 按需模式（MYSQL_DB=${MYSQL_DB}）"
    else
      SQL_LIST=($(ls "${INIT_DIR}"/*.sql 2>/dev/null | sort))
      echo "   📌 全量模式（执行 INIT_DIR 下全部 ${#SQL_LIST[@]} 个 SQL）"
    fi

    for sql in "${SQL_LIST[@]}"; do
      db=$(basename "${sql}" .sql)
      docker exec -i "${MYSQL_CNT#/}" mysql \
        -uroot -p"${MYSQL_ROOT_PASSWORD}" \
        < "${sql}" 2>&1 || true
      echo "   ✅ ${db}"
    done
    echo "   ✅ MySQL init done（${#SQL_LIST[@]} 个 SQL 已执行）"
  else
    echo "   ⚠️  没找到 MySQL 容器，跳过 init"
  fi
fi

# Step 3/5: 跑测试（所有端口/密码从 env 读）
echo ""
echo "▶ Step 3/5: 运行 mvn failsafe:integration-test"
echo "────────────────────────────────────────────────────────────────────"

set +e
cd "${PROJECT_ROOT}"

# ── MYSQL_DB — 模块→数据库名映射（mysql + postgres 共用同一个映射表） ──
MYSQL_DB="${MYSQL_DB:-}"
PG_DB="${PG_DB:-}"
if [ -z "${MYSQL_DB}" ] && [ -n "${MODULE_NAME}" ]; then
  case "${MODULE_NAME}" in
    SpringBoot-Distributed-Lock-Mysql)    MYSQL_DB="springboot_distributed_lock_mysql" ;;
    SpringBoot-Redis-Cache-Breakdown)     MYSQL_DB="springboot_redis_cache_breakdown" ;;
    SpringBoot-Dynamic-Data-Source)       MYSQL_DB="springboot_dynamic_data_source" ;;
    SpringBoot-Mybatis-Audit)             MYSQL_DB="springboot_mybatis_audit" ;;
    SpringBoot-Mybatis-Batch)             MYSQL_DB="springboot_mybatis_batch" ;;
    SpringBoot-Mybatis-Explain)           MYSQL_DB="springboot_mybatis_explain" ;;
    SpringBoot-Mybatis-Snowflake)         MYSQL_DB="springboot_mybatis_snowflake" ;;
    SpringBoot-Mysql-Redis)               MYSQL_DB="springboot_mysql_redis" ;;
    SpringBoot-Test-Mock)                 MYSQL_DB="springboot_test_mock" ;;
    SpringBoot-Transaction)                MYSQL_DB="springboot_transaction" ;;
    *)                                    MYSQL_DB="springboot_distributed_lock_mysql" ;;
  esac
fi
MYSQL_DB=""
# PG_DB 默认跟 MYSQL_DB 一样（两个路径共用 init SQL 文件名）
PG_DB="${PG_DB:-${MYSQL_DB}}"

[ -n "${MODULE_NAME}" ] && echo "🗄️  MYSQL_DB=${MYSQL_DB}  PG_DB=${PG_DB}"

echo "🔧  MySQL: ${MYSQL_HOST_VALUE}:${MYSQL_PORT_VALUE}, DB=${MYSQL_DB}"
echo "🔧  PG:    ${PG_HOST_VALUE}:${PG_PORT_VALUE}, DB=${PG_DB}"
echo "🔧  Redis: ${REDIS_HOST_VALUE}:${REDIS_PORT_VALUE}"
echo "🔧  Zookeeper: ${ZK_HOST_VALUE}:${ZK_PORT_VALUE}"

# ── 构建 Maven -D 参数 ──
MVN_D_ARGS=""
for p in "${PROFILES[@]}"; do
  case "$p" in
    mysql)
      MVN_D_ARGS+=" -Dspring.sql.init.mode=never"
      MVN_D_ARGS+=" -Dspring.datasource.url=jdbc:mysql://${MYSQL_HOST_VALUE}:${MYSQL_PORT_VALUE}/${MYSQL_DB}?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"
      MVN_D_ARGS+=" -Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver"
      MVN_D_ARGS+=" -Dspring.datasource.username=root -Dspring.datasource.password=${MYSQL_PASSWORD}"
      MVN_D_ARGS+=" -Dmysql.host=${MYSQL_HOST_VALUE} -Dmysql.port=${MYSQL_PORT_VALUE}"
      # DB 无关端口检查变量（所有 MiddlewareTCase gate() 统一读 db.host/db.port）
      MVN_D_ARGS+=" -Ddb.host=${MYSQL_HOST_VALUE} -Ddb.port=${MYSQL_PORT_VALUE}"
      ;;
    postgres)
      MVN_D_ARGS+=" -Dspring.sql.init.mode=never"
      MVN_D_ARGS+=" -Dspring.datasource.url=jdbc:postgresql://${PG_HOST_VALUE}:${PG_PORT_VALUE}/${PG_DB}"
      MVN_D_ARGS+=" -Dspring.datasource.driver-class-name=org.postgresql.Driver"
      MVN_D_ARGS+=" -Dspring.datasource.username=postgres -Dspring.datasource.password=${PG_PASSWORD_VALUE}"
      MVN_D_ARGS+=" -Dspring.profiles.active=test"
      # DB 无关端口检查变量（所有 MiddlewareTCase gate() 统一读 db.host/db.port）
      MVN_D_ARGS+=" -Ddb.host=${PG_HOST_VALUE} -Ddb.port=${PG_PORT_VALUE}"
      ;;
    redis)
      MVN_D_ARGS+=" -Dspring.redis.host=${REDIS_HOST_VALUE} -Dspring.redis.port=${REDIS_PORT_VALUE}"
      MVN_D_ARGS+=" -Dredis.host=${REDIS_HOST_VALUE} -Dredis.port=${REDIS_PORT_VALUE}"
      ;;
    zookeeper)
      MVN_D_ARGS+=" -Dzookeeper.address=${ZK_HOST_VALUE}:${ZK_PORT_VALUE}"
      MVN_D_ARGS+=" -Dzookeeper.curator.connectString=${ZK_CURATOR_CONNECT_STRING_VALUE}"
      MVN_D_ARGS+=" -Dzookeeper.host=${ZK_HOST_VALUE} -Dzookeeper.port=${ZK_PORT_VALUE}"
      ;;
    all)
      MVN_D_ARGS+=" -Dspring.sql.init.mode=never"
      MVN_D_ARGS+=" -Dspring.datasource.url=jdbc:mysql://${MYSQL_HOST_VALUE}:${MYSQL_PORT_VALUE}/${MYSQL_DB}?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"
      MVN_D_ARGS+=" -Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver"
      MVN_D_ARGS+=" -Dspring.datasource.username=root -Dspring.datasource.password=${MYSQL_PASSWORD}"
      MVN_D_ARGS+=" -Dmysql.host=${MYSQL_HOST_VALUE} -Dmysql.port=${MYSQL_PORT_VALUE}"
      MVN_D_ARGS+=" -Dspring.redis.host=${REDIS_HOST_VALUE} -Dspring.redis.port=${REDIS_PORT_VALUE}"
      MVN_D_ARGS+=" -Dredis.host=${REDIS_HOST_VALUE} -Dredis.port=${REDIS_PORT_VALUE}"
      MVN_D_ARGS+=" -Dzookeeper.address=${ZK_HOST_VALUE}:${ZK_PORT_VALUE}"
      MVN_D_ARGS+=" -Dzookeeper.curator.connectString=${ZK_CURATOR_CONNECT_STRING_VALUE}"
      MVN_D_ARGS+=" -Dzookeeper.host=${ZK_HOST_VALUE} -Dzookeeper.port=${ZK_PORT_VALUE}"
      ;;
  esac
done

# cluster override 的 mvn_override 会覆盖默认参数
FINAL_D_ARGS="${MVN_D_ARGS} ${CLUSTER_MVN_ARGS}"
[ -n "${CLUSTER_MVN_ARGS}" ] && echo "   🔧 cluster mvn_override: ${CLUSTER_MVN_ARGS}"

if [ -n "${MODULE_NAME}" ]; then
  mvn -pl "${MODULE_NAME}" -am integration-test \
    -Pintegration-test \
    -Dspring.profiles.active=test \
    ${FINAL_D_ARGS} \
    -DfailIfNoTests=false
else
  mvn integration-test \
    -Pintegration-test \
    -Dspring.profiles.active=test \
    ${FINAL_D_ARGS} \
    -DfailIfNoTests=false
fi
TEST_EXIT_CODE=$?
set -e

echo "────────────────────────────────────────────────────────────────────"

# Step 4/5: 收集测试报告
echo ""
echo "▶ Step 4/5: 收集测试报告 → ${REPORTS_DIR}"
echo "────────────────────────────────────────────────────────────────────"

if [ -n "${MODULE_NAME}" ]; then
  TARGET_MODULES=("${MODULE_NAME}")
else
  TARGET_MODULES=()
  for dir in ${PROJECT_ROOT}/*/target/failsafe-reports; do
    [ -d "${dir}" ] && TARGET_MODULES+=("$(basename $(dirname $(dirname ${dir})))")
  done
fi

COLLECTED=0
for mod in "${TARGET_MODULES[@]}"; do
  MOD_TARGET="${PROJECT_ROOT}/${mod}/target"
  if [ ! -d "${MOD_TARGET}" ]; then
    continue
  fi
  DEST="${REPORTS_DIR}/${mod}/${REPORT_TS}"
  mkdir -p "${DEST}"

  MOD_COLLECTED=0
  if [ -d "${MOD_TARGET}/failsafe-reports" ]; then
    cp -r "${MOD_TARGET}/failsafe-reports" "${DEST}/" 2>/dev/null && MOD_COLLECTED=$((MOD_COLLECTED + 1))
  fi
  if [ -d "${MOD_TARGET}/site/jacoco" ]; then
    mkdir -p "${DEST}/jacoco"
    cp -r "${MOD_TARGET}/site/jacoco" "${DEST}/jacoco/" 2>/dev/null && MOD_COLLECTED=$((MOD_COLLECTED + 1))
  fi

  if [ ${MOD_COLLECTED} -gt 0 ]; then
    echo "   ✅ ${mod} → ${DEST}"
    COLLECTED=$((COLLECTED + 1))
  fi
done

if [ ${COLLECTED} -eq 0 ]; then
  echo "   ⚠️  未找到任何报告"
fi

# Step 5/5: 销毁栈
echo ""
echo "▶ Step 5/5: 销毁栈 (reports 已收集)"
${COMPOSE} down -v 2>&1 | tail -5

# 汇总
echo ""
echo "═══════════════════════════════════════════════════════════════════"
if [ ${TEST_EXIT_CODE} -eq 0 ]; then
  echo "  ✅  BUILD SUCCESS"
else
  echo "  ❌  BUILD FAILURE (exit code: ${TEST_EXIT_CODE})"
fi
echo "  📦  报告目录: ${REPORTS_DIR}"
echo "═══════════════════════════════════════════════════════════════════"

exit ${TEST_EXIT_CODE}
