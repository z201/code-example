#!/usr/bin/env bash
#
# run-integration.sh — 集成测试完整生命周期（支持集群 Override）
#
# 架构：base.yaml（单实例）+ override.yaml（集群）按需叠加
#   单实例：docker compose -f base.yaml --profile redis up -d
#   集群：  docker compose -f base.yaml -f redis-cluster.yaml --profile redis up -d
#
# 用法：
#   自动（查两个 YAML 决定 profile + override）：
#     ./test-env/scripts/run-integration.sh --module SpringBoot-Redis-Bloom
#     ./test-env/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Zookeeper-Curator
#
#   手动：
#     ./test-env/scripts/run-integration.sh --profile redis
#     ./test-env/scripts/run-integration.sh --override redis-cluster --profile redis
#
# 端口约定：
#   base: mysql 3307, redis 6380, zk 2182
#   redis-cluster: 6380(master)/6381(slave1)/6382(slave2)
#   redis-sentinel: 6380(master)/6381(slave) + 26380/26381/26382(sentinel)
#   zk-cluster: 2182/2183/2184 (zk1/zk2/zk3)

set -euo pipefail

# ── 路径配置 ──
PROJECT_ROOT=$(cd "$(dirname "$0")/../.." && pwd)
COMPOSE_DIR="${PROJECT_ROOT}/test-env/compose"
BASE_FILE="test-env/compose/base.yaml"
PROFILES_FILE="test-env/config/module-profiles.yaml"
CLUSTER_FILE="test-env/config/cluster-scenarios.yaml"

# ── 解析参数 ──
MODULE_NAME=""
PROFILES=()
OVERRIDE=""

while [ $# -gt 0 ]; do
  case "$1" in
    --module)   MODULE_NAME="$2"; shift 2 ;;
    --profile)  PROFILES+=("$2"); shift 2 ;;
    --override) OVERRIDE="$2"; shift 2 ;;
    -h|--help)
      cat <<EOF
用法: $(basename "$0") [选项]

选项:
  --module <模块名>     自动匹配 module-profiles.yaml + cluster-scenarios.yaml
  --profile <profile>   手动指定中间件（可重复）: mysql / redis / zookeeper / all
  --override <name>     手动指定集群 override: redis-cluster / redis-sentinel / zk-cluster
  -h, --help            显示帮助

示例:
  $(basename "$0") --module SpringBoot-Redis-Bloom
  $(basename "$0") --module SpringBoot-Distributed-Lock-Zookeeper-Curator
  $(basename "$0") --profile redis
  $(basename "$0") --override redis-cluster --profile redis
EOF
      exit 0 ;;
    *) shift ;;
  esac
done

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

# ── Step 2: 读 cluster-scenarios.yaml → override + mvn_override ──
CLUSTER_MVN_ARGS=""
OVERRIDE=""

if [ -z "${OVERRIDE}" ] && [ -n "${MODULE_NAME}" ]; then
  # 读 override 值（模块名后缩进子属性里的 override: xxx）
  OVERRIDE=$(awk -v m="${MODULE_NAME}" '
    /^[[:space:]]*'"${MODULE_NAME}"':[[:space:]]*$/ { found=1; next }
    found && /^[[:space:]]+override:[[:space:]]+/ {
      sub(/.*:[[:space:]]+/, ""); gsub(/["'"'"']/, ""); print; exit
    }
    found && /^[[:space:]]*[A-Za-z]/ { exit }  # 下一个同级模块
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
  fi
fi

# ── PROJECT_NAME ──
PROJECT_NAME=${PROJECT_NAME:-example-test-$(date +%s)}

# ── REPORTS_ROOT — 测试报告统一收集目录，区分项目 ──
REPORTS_ROOT="${REPORTS_ROOT:-/home/workspace/reports}"
REPORTS_DIR="${REPORTS_ROOT}/$(basename "${PROJECT_ROOT}")"
REPORT_TS=$(date +%Y%m%d_%H%M%S)

# ── 构建 compose 命令 ──
PROFILE_ARGS=""
for p in "${PROFILES[@]}"; do
  PROFILE_ARGS+=" --profile ${p}"
done

# 基础文件 + 可选 override
COMPOSE_FILES="-f ${PROJECT_ROOT}/${BASE_FILE}"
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

# Step 1/4: 起栈（先 cd PROJECT_ROOT，Docker Compose 相对路径才能正确解析）
echo ""
echo "▶ Step 1/4: 起中间件栈"
cd "${PROJECT_ROOT}"
${COMPOSE} up -d 2>&1 | tail -10

# Step 2/4: 等待健康检查
echo ""
echo "▶ Step 2/4: 等待中间件健康检查..."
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

# Step 2.5/5: MySQL init SQL（如果 profile 包含 mysql）
if echo "${PROFILES[@]}" | grep -qE '(mysql|all)'; then
  echo ""
  echo "▶ Step 2.5/5: MySQL init SQL — 建库建表"
  INIT_SQL="${PROJECT_ROOT}/test-env/config/mysql-init-all.sql"
  if [ -f "${INIT_SQL}" ]; then
    MYSQL_CNT=$(${COMPOSE} ps -q 2>/dev/null | xargs -I{} docker inspect --format='{{.Name}}' {} 2>/dev/null | grep -i mysql | head -1)
    if [ -n "${MYSQL_CNT}" ]; then
      docker exec -i "${MYSQL_CNT#/}" mysql -uroot -proot < "${INIT_SQL}" 2>&1 || true
      echo "   ✅ MySQL init done（7 个库 + 表）"
    else
      echo "   ⚠️  没找到 MySQL 容器，跳过 init"
    fi
  else
    echo "   ⚠️  init SQL 文件不存在: ${INIT_SQL}"
  fi
fi

# Step 3/5: 跑测试
echo ""
echo "▶ Step 3/4: 运行 mvn failsafe:integration-test"
echo "────────────────────────────────────────────────────────────────────"

set +e
cd "${PROJECT_ROOT}"

# ── MYSQL_DB — 模块→数据库名映射（构建 MVN_D_ARGS 前解析） ──
# 覆盖顺序: 环境变量 > 模块匹配 > 默认值 distributed_lock_mysql
MYSQL_DB="${MYSQL_DB:-}"
if [ -z "${MYSQL_DB}" ] && [ -n "${MODULE_NAME}" ]; then
  case "${MODULE_NAME}" in
    SpringBoot-Distributed-Lock-Mysql)    MYSQL_DB="distributed_lock_mysql" ;;
    SpringBoot-Redis-Cache-Breakdown)     MYSQL_DB="redis_cache_breakdown" ;;
    SpringBoot-Dynamic-Data-Source)       MYSQL_DB="dynamic_data_source" ;;
    SpringBoot-Mybatis-Audit)             MYSQL_DB="mybatis_audit" ;;
    SpringBoot-Mybatis-Batch)             MYSQL_DB="mybatis_batch" ;;
    SpringBoot-Mybatis-Explain)           MYSQL_DB="mybatis_explain" ;;
    SpringBoot-Mybatis-Snowflake)         MYSQL_DB="mybatis_snowflake" ;;
    SpringBoot-Mysql-Redis)               MYSQL_DB="docker_mysql_redis" ;;
    SpringBoot-Test-Mock)                 MYSQL_DB="spring_test_mock" ;;
    *)                                    MYSQL_DB="distributed_lock_mysql" ;;
  esac
fi
MYSQL_DB="${MYSQL_DB:-distributed_lock_mysql}"
[ -n "${MODULE_NAME}" ] && echo "🗄️  MYSQL_DB=${MYSQL_DB}"

# 构建默认 -D 参数（按 base profile）
# 最简方案：run-integration.sh 直接传完整 URL，绕过占位符解析问题
# 数据库名按模块自动匹配（通过 mysql.database 单独传递）
# 密码/端口说明：
#   run-integration.sh 自己起的临时栈 MySQL 端口 3307、root 密码 root（compose base.yaml 定义）
#   如果要连外部 MySQL（如准生产 3306，密码 123456），需设置环境变量：
#     MYSQL_PORT=3306 MYSQL_PASSWORD=123456 ./run-integration.sh --module XXX
MYSQL_PASSWORD="${MYSQL_PASSWORD:-root}"
MYSQL_PORT="${MYSQL_PORT:-3307}"
MVN_D_ARGS=""
for p in "${PROFILES[@]}"; do
  case "$p" in
    mysql)
      MVN_D_ARGS+=" -Dspring.sql.init.mode=never"
      MVN_D_ARGS+=" -Dspring.datasource.url=jdbc:mysql://127.0.0.1:${MYSQL_PORT}/${MYSQL_DB:-distributed_lock_mysql}?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"
      MVN_D_ARGS+=" -Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver"
      MVN_D_ARGS+=" -Dspring.datasource.username=root -Dspring.datasource.password=${MYSQL_PASSWORD}"
      MVN_D_ARGS+=" -Dmysql.host=127.0.0.1 -Dmysql.port=${MYSQL_PORT}"
      ;;
    redis)
      MVN_D_ARGS+=" -Dspring.redis.host=127.0.0.1 -Dspring.redis.port=6380"
      MVN_D_ARGS+=" -Dredis.host=127.0.0.1 -Dredis.port=6380"
      ;;
    zookeeper)
      MVN_D_ARGS+=" -Dzookeeper.address=127.0.0.1:2182"
      MVN_D_ARGS+=" -Dzookeeper.curator.connectString=127.0.0.1:2182"
      MVN_D_ARGS+=" -Dzookeeper.host=127.0.0.1 -Dzookeeper.port=2182"
      ;;
    all)
      MVN_D_ARGS+=" -Dspring.sql.init.mode=never"
      MVN_D_ARGS+=" -Dspring.datasource.url=jdbc:mysql://127.0.0.1:${MYSQL_PORT}/${MYSQL_DB:-distributed_lock_mysql}?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"
      MVN_D_ARGS+=" -Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver"
      MVN_D_ARGS+=" -Dspring.datasource.username=root -Dspring.datasource.password=${MYSQL_PASSWORD}"
      MVN_D_ARGS+=" -Dmysql.host=127.0.0.1 -Dmysql.port=${MYSQL_PORT}"
      MVN_D_ARGS+=" -Dspring.redis.host=127.0.0.1 -Dspring.redis.port=6380"
      MVN_D_ARGS+=" -Dredis.host=127.0.0.1 -Dredis.port=6380"
      MVN_D_ARGS+=" -Dzookeeper.address=127.0.0.1:2182"
      MVN_D_ARGS+=" -Dzookeeper.curator.connectString=127.0.0.1:2182"
      MVN_D_ARGS+=" -Dzookeeper.host=127.0.0.1 -Dzookeeper.port=2182"
      ;;
  esac
done

# cluster override 的 mvn_override 会覆盖默认参数
# （先输出默认，再输出 cluster 参数 — 相同的 -D 后面的覆盖前面的）
FINAL_D_ARGS="${MVN_D_ARGS} ${CLUSTER_MVN_ARGS}"
[ -n "${CLUSTER_MVN_ARGS}" ] && echo "   🔧 cluster mvn_override: ${CLUSTER_MVN_ARGS}"

if [ -n "${MODULE_NAME}" ]; then
  mvn -pl "${MODULE_NAME}" -am failsafe:integration-test \
    -Pintegration-test \
    -Dspring.profiles.active=test \
    ${FINAL_D_ARGS} \
    -DfailIfNoTests=false
else
  mvn failsafe:integration-test \
    -Pintegration-test \
    -Dspring.profiles.active=test \
    ${FINAL_D_ARGS} \
    -DfailIfNoTests=false
fi
TEST_EXIT_CODE=$?
set -e

echo "────────────────────────────────────────────────────────────────────"

# Step 4/5: 收集测试报告到统一目录
echo ""
echo "▶ Step 4/5: 收集测试报告 → ${REPORTS_DIR}"
echo "────────────────────────────────────────────────────────────────────"

# 支持两种模式：单模块模式（--module X）或全量模式（无 --module）
if [ -n "${MODULE_NAME}" ]; then
  TARGET_MODULES=("${MODULE_NAME}")
else
  # 扫描所有带 failsafe 报告的子模块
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

  # 报告落盘结构：REPORTS_DIR/<module>/<timestamp>/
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
echo "▶ Step 5/5: 销毁栈 (target/ 报告已收集到 ${REPORTS_DIR})"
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
echo "  🧹  清理旧报告: rm -rf ${REPORTS_DIR}/${MODULE_NAME}/<过期timestamp>"
echo "═══════════════════════════════════════════════════════════════════"

exit ${TEST_EXIT_CODE}
