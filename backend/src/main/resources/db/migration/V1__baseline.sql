-- V1: schema goc, lay nguyen tu database do Hibernate (ddl-auto: update) tao o commit 1fc6222.
-- Database cu da co cac bang nay nen duoc danh dau (baseline) la da chay V1, khong chay lai file nay.
-- Khong sua file nay. Moi thay doi schema la mot migration moi.

SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `categories` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `customers` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `address` varchar(255) DEFAULT NULL,
  `debt` decimal(12,2) DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  `name` varchar(100) NOT NULL,
  `phone` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `departments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `employees` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `address` varchar(500) DEFAULT NULL,
  `base_salary` decimal(12,2) NOT NULL,
  `birth_date` date DEFAULT NULL,
  `created_date` datetime(6) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `end_date` date DEFAULT NULL,
  `gender` varchar(10) DEFAULT NULL,
  `id_card` varchar(20) DEFAULT NULL,
  `name` varchar(100) NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `start_date` date DEFAULT NULL,
  `updated_date` datetime(6) DEFAULT NULL,
  `department_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK_employee_department` (`department_id`),
  CONSTRAINT `FK_employee_department` FOREIGN KEY (`department_id`) REFERENCES `departments` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `forecast_predictions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actual_demand7days` int DEFAULT NULL,
  `avg_daily_demand` double DEFAULT NULL,
  `confidence_score` double DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `current_stock` int DEFAULT NULL,
  `daily_forecast_json` text,
  `days_until_stockout` int DEFAULT NULL,
  `eoq` int DEFAULT NULL,
  `forecast_date` date NOT NULL,
  `mae` double DEFAULT NULL,
  `mape` double DEFAULT NULL,
  `model_scores_json` text,
  `model_used` varchar(50) DEFAULT NULL,
  `predicted_demand7days` int DEFAULT NULL,
  `recommended_reorder_qty` int DEFAULT NULL,
  `reorder_point` int DEFAULT NULL,
  `safety_stock` int DEFAULT NULL,
  `stockout_risk` enum('CRITICAL','HIGH','LOW','MEDIUM') DEFAULT NULL,
  `product_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_forecast_product_date` (`product_id`,`forecast_date`),
  KEY `idx_forecast_date` (`forecast_date`),
  CONSTRAINT `FKmkww0cv27b8xwfx400b8loink` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `inventory_audit_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `change_quantity` int NOT NULL,
  `changed_date` datetime(6) DEFAULT NULL,
  `new_quantity` int NOT NULL,
  `old_quantity` int NOT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `changed_by` bigint DEFAULT NULL,
  `product_id` bigint DEFAULT NULL,
  `transaction_id` bigint DEFAULT NULL,
  `warehouse_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKkl8xrqp323hjdbqyr47o12k7y` (`changed_by`),
  KEY `FKe6rgqw28equ5k3unuew9s0muo` (`product_id`),
  KEY `FKafm6kfhtpqchq07oai104ecnx` (`transaction_id`),
  KEY `FKlcmw2tke31h4fpe6sx1vc9kyw` (`warehouse_id`),
  CONSTRAINT `FKafm6kfhtpqchq07oai104ecnx` FOREIGN KEY (`transaction_id`) REFERENCES `inventory_transactions` (`id`),
  CONSTRAINT `FKe6rgqw28equ5k3unuew9s0muo` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`),
  CONSTRAINT `FKkl8xrqp323hjdbqyr47o12k7y` FOREIGN KEY (`changed_by`) REFERENCES `employees` (`id`),
  CONSTRAINT `FKlcmw2tke31h4fpe6sx1vc9kyw` FOREIGN KEY (`warehouse_id`) REFERENCES `warehouses` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `inventory_balances` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `average_cost` decimal(12,2) DEFAULT NULL,
  `last_updated` datetime(6) DEFAULT NULL,
  `quantity` int NOT NULL,
  `product_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6o96ivhmp9l312t4nbhqqg90h` (`warehouse_id`,`product_id`),
  KEY `FKqw6smiei06waf7ypay634p5ox` (`product_id`),
  CONSTRAINT `FK8mc6vipfwu7mhu2t37x1nbkib` FOREIGN KEY (`warehouse_id`) REFERENCES `warehouses` (`id`),
  CONSTRAINT `FKqw6smiei06waf7ypay634p5ox` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `inventory_transaction_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `note` varchar(255) DEFAULT NULL,
  `quantity` int NOT NULL,
  `subtotal` decimal(15,2) DEFAULT NULL,
  `unit_price` decimal(12,2) NOT NULL,
  `product_id` bigint NOT NULL,
  `transaction_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKeha4ygls4fy4ixg9lmhmk380l` (`product_id`),
  KEY `FKipr0ltq8sfdl7evktqsseaqc8` (`transaction_id`),
  CONSTRAINT `FKeha4ygls4fy4ixg9lmhmk380l` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`),
  CONSTRAINT `FKipr0ltq8sfdl7evktqsseaqc8` FOREIGN KEY (`transaction_id`) REFERENCES `inventory_transactions` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `inventory_transactions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_date` datetime(6) NOT NULL,
  `note` varchar(255) DEFAULT NULL,
  `reason` enum('ADJUST','PURCHASE','RETURN','SALE') NOT NULL,
  `status` enum('CANCELLED','COMPLETED','PENDING') NOT NULL,
  `total_amount` decimal(15,2) DEFAULT NULL,
  `transaction_code` varchar(50) NOT NULL,
  `transaction_date` datetime(6) NOT NULL,
  `type` enum('IN','OUT') NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `order_id` bigint DEFAULT NULL,
  `supplier_id` bigint DEFAULT NULL,
  `warehouse_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKsr3cl74j54bbkcpqv9p70hedw` (`transaction_code`),
  KEY `FKjcpd725xjfv6sovo5t7y33b3f` (`created_by`),
  KEY `FK34icjdnh4bp4eni6hhjdhbbjl` (`order_id`),
  KEY `FKe7nitgm74v1gxhgml79n42bnn` (`supplier_id`),
  KEY `FKsc86hthwao79b1a2ctk45s1fx` (`warehouse_id`),
  CONSTRAINT `FK34icjdnh4bp4eni6hhjdhbbjl` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`),
  CONSTRAINT `FKe7nitgm74v1gxhgml79n42bnn` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`id`),
  CONSTRAINT `FKjcpd725xjfv6sovo5t7y33b3f` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`),
  CONSTRAINT `FKsc86hthwao79b1a2ctk45s1fx` FOREIGN KEY (`warehouse_id`) REFERENCES `warehouses` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `order_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `price` decimal(12,2) NOT NULL,
  `quantity` int NOT NULL,
  `subtotal` decimal(12,2) NOT NULL,
  `order_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK_item_order` (`order_id`),
  KEY `FK_item_product` (`product_id`),
  CONSTRAINT `FK_item_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`),
  CONSTRAINT `FK_item_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `orders` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_date` datetime(6) NOT NULL,
  `paid_amount` decimal(15,2) DEFAULT NULL,
  `payment_status` enum('PAID','PARTIAL','UNPAID') DEFAULT NULL,
  `remaining_debt` decimal(15,2) DEFAULT NULL,
  `status` enum('CANCELLED','COMPLETED','CONFIRMED','PENDING','PROCESSING','SHIPPING') DEFAULT NULL,
  `total` decimal(12,2) DEFAULT NULL,
  `customer_id` bigint DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK_order_customer` (`customer_id`),
  KEY `FK_order_employee` (`employee_id`),
  CONSTRAINT `FK_order_customer` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`),
  CONSTRAINT `FK_order_employee` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `payments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` decimal(15,2) NOT NULL,
  `created_date` datetime(6) NOT NULL,
  `note` text,
  `payment_date` datetime(6) NOT NULL,
  `payment_method` enum('BANK_TRANSFER','CASH','CHEQUE') NOT NULL,
  `reference` varchar(100) DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `customer_id` bigint NOT NULL,
  `order_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK44957q7sogi6mtk6hs19kgycu` (`created_by`),
  KEY `FK45dp0030s8e3myd8n6ky4e79g` (`customer_id`),
  KEY `FK81gagumt0r8y3rmudcgpbk42l` (`order_id`),
  CONSTRAINT `FK44957q7sogi6mtk6hs19kgycu` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`),
  CONSTRAINT `FK45dp0030s8e3myd8n6ky4e79g` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`),
  CONSTRAINT `FK81gagumt0r8y3rmudcgpbk42l` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `products` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `buy_price` decimal(12,2) DEFAULT NULL,
  `code` varchar(50) NOT NULL,
  `name` varchar(100) NOT NULL,
  `sell_price` decimal(12,2) DEFAULT NULL,
  `stock` int DEFAULT NULL,
  `unit` varchar(255) DEFAULT NULL,
  `category_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK57ivhy5aj3qfmdvl6vxdfjs4p` (`code`),
  KEY `FK_product_category` (`category_id`),
  CONSTRAINT `FK_product_category` FOREIGN KEY (`category_id`) REFERENCES `categories` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `refresh_tokens` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `expiry_date` datetime(6) NOT NULL,
  `revoked` bit(1) NOT NULL,
  `token` varchar(255) NOT NULL,
  `user_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKghpmfn23vmxfu3spu3lfg4r2d` (`token`),
  UNIQUE KEY `UK7tdcd6ab5wsgoudnvj7xf1b7l` (`user_id`),
  CONSTRAINT `FK1lih5y2npsf8u5o3vhdb9y0os` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `roles` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `salaries` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actual_work_days` int NOT NULL,
  `allowance` decimal(15,2) DEFAULT NULL,
  `base_salary` decimal(15,2) NOT NULL,
  `bonus` decimal(15,2) DEFAULT NULL,
  `created_date` datetime(6) DEFAULT NULL,
  `deduction` decimal(15,2) DEFAULT NULL,
  `is_paid` bit(1) DEFAULT NULL,
  `leave_days` int DEFAULT NULL,
  `month` int NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `overtime_hours` double DEFAULT NULL,
  `overtime_pay` decimal(15,2) DEFAULT NULL,
  `paid_date` date DEFAULT NULL,
  `total_salary` decimal(15,2) NOT NULL,
  `updated_date` datetime(6) DEFAULT NULL,
  `work_days` int NOT NULL,
  `year` int NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `employee_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK_salary_employee_period` (`employee_id`,`month`,`year`),
  KEY `FK2b4y8rbq3nhc0mdcn8hop0bpn` (`created_by`),
  CONSTRAINT `FK1utmvufusgyktdtbmo4xfas10` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`id`),
  CONSTRAINT `FK2b4y8rbq3nhc0mdcn8hop0bpn` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `salary_configs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_date` datetime(6) NOT NULL,
  `insurance_percent` double NOT NULL,
  `is_active` bit(1) NOT NULL,
  `kpi_bonus_percent` double NOT NULL,
  `last_modified_date` datetime(6) DEFAULT NULL,
  `late_penalty_per_time` bigint NOT NULL,
  `meal_allowance` bigint NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `overtime_rate` double NOT NULL,
  `phone_allowance` bigint NOT NULL,
  `sales_commission_percent` double NOT NULL,
  `tax_deduction` bigint NOT NULL,
  `tax_rate` double NOT NULL,
  `transport_allowance` bigint NOT NULL,
  `updated_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKrrhrhlby6vapwcs8n07yxoor1` (`updated_by`),
  CONSTRAINT `FKrrhrhlby6vapwcs8n07yxoor1` FOREIGN KEY (`updated_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `suppliers` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `address` varchar(500) DEFAULT NULL,
  `code` varchar(50) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `name` varchar(200) NOT NULL,
  `note` varchar(255) DEFAULT NULL,
  `phone` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK8kh5crh75ye2imfi5yv37p61o` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `tasks` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `completed_date` datetime(6) DEFAULT NULL,
  `created_date` datetime(6) NOT NULL,
  `deadline` datetime(6) NOT NULL,
  `description` text,
  `last_modified_date` datetime(6) DEFAULT NULL,
  `priority` enum('HIGH','LOW','MEDIUM','URGENT') NOT NULL,
  `progress` int DEFAULT NULL,
  `result` text,
  `status` enum('CANCELLED','COMPLETED','IN_PROGRESS','REVIEW','TODO') NOT NULL,
  `title` varchar(200) NOT NULL,
  `assigned_by` bigint NOT NULL,
  `assigned_to` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKj4ejbrghwmfxncp8ok1vc6129` (`assigned_by`),
  KEY `FKc2y22d6enhsanvjek24wis1ly` (`assigned_to`),
  CONSTRAINT `FKc2y22d6enhsanvjek24wis1ly` FOREIGN KEY (`assigned_to`) REFERENCES `employees` (`id`),
  CONSTRAINT `FKj4ejbrghwmfxncp8ok1vc6129` FOREIGN KEY (`assigned_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `email` varchar(255) NOT NULL,
  `locked` bit(1) DEFAULT NULL,
  `password` varchar(255) NOT NULL,
  `username` varchar(50) NOT NULL,
  `employee_id` bigint DEFAULT NULL,
  `role_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`),
  UNIQUE KEY `UKr43af9ap4edm43mmtq01oddj6` (`username`),
  UNIQUE KEY `UKd1s31g1a7ilra77m65xmka3ei` (`employee_id`),
  KEY `FK_user_role` (`role_id`),
  CONSTRAINT `FK_user_employee` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`id`),
  CONSTRAINT `FK_user_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `warehouses` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` tinyint(1) DEFAULT '1',
  `address` varchar(500) DEFAULT NULL,
  `code` varchar(50) NOT NULL,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6herdbg4x5wp6gkor8epv73oc` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET FOREIGN_KEY_CHECKS = 1;
