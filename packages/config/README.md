# packages/config

共享工程配置：ESLint、TypeScript、Tailwind、Prettier 等。

- 各端通过 `extends` 复用，不要在各端重复维护同一份规则。
- 配置变更需兼容所有消费方。