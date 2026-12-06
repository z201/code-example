package cn.z201.example.distributed.zookeeper.curator;

import lombok.extern.slf4j.Slf4j;
import org.apache.curator.framework.CuratorFramework;
import org.apache.curator.framework.recipes.cache.PathChildrenCache;
import org.apache.curator.framework.recipes.cache.PathChildrenCacheEvent;
import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.ZooDefs;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.concurrent.CountDownLatch;

/**
 * @author z201.coding@gmail.com
 **/
@Slf4j
@Component
public class DistributedLockZookeeperCuratorTool implements InitializingBean {

    private final static String ROOT_PATH_LOCK = "lock";

    @Resource(name = "curatorFramework")
    private CuratorFramework curatorFramework;

    public String createPathKey(String path) {
        return "/" + ROOT_PATH_LOCK + "/" + path;
    }

    /**
     * 释放分布式锁
     */
    public boolean releaseDistributedLock(String path) {
        try {
            if (curatorFramework.checkExists().forPath(path) != null) {
                curatorFramework.delete().forPath(path);
            }
        }
        catch (Exception e) {
            log.error("failed to release lock");
            return false;
        }
        return true;
    }

    /**
     * 创建 watcher 事件
     * ⚠️ Curator PathChildrenCacheEvent.getData() 对以下事件类型返回 null：
     *   - INITIALIZED（首次缓存同步完成，无子节点数据）
     *   - CONNECTION_SUSPENDED / RECONNECTED / LOST（连接事件，无节点）
     *   - CHILD_REMOVED（节点已被删除，数据可能已清理）
     * 必须判 null + 过滤事件类型，否则 NPE。
     */
    private void addWatcher(String path) throws Exception {
        final PathChildrenCache cache = new PathChildrenCache(curatorFramework, path, false);
        cache.start(PathChildrenCache.StartMode.POST_INITIALIZED_EVENT);
        cache.getListenable().addListener((client, event) -> {
            // 只关心 CHILD_ADDED（新锁创建）和 CHILD_REMOVED（锁释放）
            PathChildrenCacheEvent.Type type = event.getType();
            if (type != PathChildrenCacheEvent.Type.CHILD_ADDED
                && type != PathChildrenCacheEvent.Type.CHILD_REMOVED) {
                return;
            }
            // getData() 可能为 null（见方法注释）
            if (event.getData() == null) {
                return;
            }
            log.info("lock path change: type={}, path={}", type, event.getData().getPath());
        });
    }

    /**
     * 初始化创建永久父节点
     */
    @Override
    public void afterPropertiesSet() {
        curatorFramework = curatorFramework.usingNamespace("lock-namespace");
        String path = "/" + ROOT_PATH_LOCK;
        try {
            if (curatorFramework.checkExists().forPath(path) == null) {
                curatorFramework.create().creatingParentsIfNeeded().withMode(CreateMode.PERSISTENT)
                        .withACL(ZooDefs.Ids.OPEN_ACL_UNSAFE).forPath(path);
            }
            addWatcher(path);
        }
        catch (Exception e) {
            log.error("connect zookeeper fail，please check the log >> {}", e.getMessage(), e);
        }
    }

}
