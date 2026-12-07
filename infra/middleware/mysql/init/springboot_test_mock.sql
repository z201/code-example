-- Test-Mock 模块 init SQL
-- 仅建空库，IntegrationTCase 全用 Mockito mock，不查真实表
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS `springboot_test_mock` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
