-- Two members, ids 2 and 3, in status 100, as an application keeps a row whose status a check reads; and one bucket, id 2, of
-- the default type, as a row made with the column's default holds it
create table if not exists m_member (id int primary key, status_enum int);
merge into m_member values (2, 100);
merge into m_member values (3, 100);
create table if not exists m_bucket (id int primary key, bucket_type varchar(50) default 'LOAN' not null);
merge into m_bucket values (2, 'LOAN');
