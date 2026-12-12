-- One member, id 2, in status 100, as an application keeps a row whose status a check reads
create table if not exists m_member (id int primary key, status_enum int);
merge into m_member values (2, 100);
