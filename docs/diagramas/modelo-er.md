# Modelo entidad-relación

Generado desde el esquema real. Se muestran claves y atributos principales;
el detalle completo está en el [diccionario de datos](../diccionario-de-datos.md).

```mermaid
erDiagram
    users {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar status
    }
    roles {
        bigint id PK
        varchar name UK
    }
    user_roles {
        bigint user_id PK,FK
        bigint role_id PK,FK
    }
    people {
        bigint id PK
        varchar code UK
        varchar document_number UK
        varchar first_name
        varchar paternal_surname
        bigint user_id FK,UK
    }
    menus {
        bigint id PK
        varchar name
    }
    menu_roles {
        bigint menu_id PK,FK
        bigint role_id PK,FK
    }
    equipment_categories {
        bigint id PK
        varchar name UK
    }
    equipments {
        bigint id PK
        varchar name
        varchar code UK
        varchar serial_number UK
        varchar availability
        varchar equipment_condition
        bigint equipment_category_id FK
    }
    kits {
        bigint id PK
        varchar name
        varchar code UK
    }
    kit_items {
        bigint kit_id PK,FK
        bigint equipment_id PK,FK,UK
    }
    loans {
        bigint id PK
        varchar code UK
        bigint requester_id FK
        bigint kit_id FK
        varchar status
        timestamptz scheduled_pickup_at
        timestamptz scheduled_return_at
        bigint registered_by_id FK
        bigint delivered_by_id FK
        bigint received_by_id FK
        boolean returned_late
    }
    loan_items {
        bigint id PK
        bigint loan_id FK,UK
        bigint equipment_id FK,UK
    }
    system_settings {
        smallint id PK
        bigint updated_by_id FK
    }
    business_hours {
        smallint day_of_week PK
    }
    role_loan_limits {
        bigint role_id PK,FK
    }
    users ||--o{ user_roles : "user_id"
    roles ||--o{ user_roles : "role_id"
    users |o--o| people : "user_id"
    menus ||--o{ menu_roles : "menu_id"
    roles ||--o{ menu_roles : "role_id"
    equipment_categories ||--o{ equipments : "equipment_category_id"
    kits ||--o{ kit_items : "kit_id"
    equipments ||--o| kit_items : "equipment_id"
    users ||--o{ loans : "requester_id"
    kits |o--o{ loans : "kit_id"
    users ||--o{ loans : "registered_by_id"
    users |o--o{ loans : "delivered_by_id"
    users |o--o{ loans : "received_by_id"
    loans ||--o{ loan_items : "loan_id"
    equipments ||--o{ loan_items : "equipment_id"
    users |o--o{ system_settings : "updated_by_id"
    roles ||--o| role_loan_limits : "role_id"
```
