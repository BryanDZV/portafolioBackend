CREATE TABLE admin_users (
                             id       UUID         NOT NULL,
                             email    VARCHAR(255) NOT NULL,
                             password VARCHAR(255) NOT NULL,
                             CONSTRAINT admin_users_pkey PRIMARY KEY (id),
                             CONSTRAINT ukcp8822350s9vtyww7xdbgeuvu UNIQUE (email)
);

CREATE TABLE projects (
                          id          UUID         NOT NULL,
                          category    VARCHAR(255) NOT NULL,
                          created_at  TIMESTAMP(6) NOT NULL,
                          description TEXT,
                          github_url  VARCHAR(255),
                          image_url   VARCHAR(255),
                          live_url    VARCHAR(255),
                          title       VARCHAR(255),
                          CONSTRAINT projects_pkey PRIMARY KEY (id),
                          CONSTRAINT projects_category_check
                              CHECK (category IN ('FRONTEND', 'BACKEND', 'FULLSTACK'))
);

CREATE TABLE project_tech_stack (
                                    project_id UUID NOT NULL,
                                    tech_stack VARCHAR(255),
                                    CONSTRAINT fk7w262lv0btlw1x6rm97f7o69o
                                        FOREIGN KEY (project_id) REFERENCES projects (id)
);