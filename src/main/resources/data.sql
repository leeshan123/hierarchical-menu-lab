insert into parent_menu (id, parent_id, menu_name, url, sort_order, use_yn) values
(1, null, '상품', '/products', 1, 'Y'),
(2, 1, '의류', '/products/clothes', 1, 'Y'),
(3, 2, '상의', '/products/clothes/top', 1, 'Y'),
(4, 2, '하의', '/products/clothes/bottom', 2, 'Y'),
(5, 1, '전자제품', '/products/electronics', 2, 'Y'),
(6, 5, '노트북', '/products/electronics/laptop', 1, 'Y'),
(7, null, '고객센터', '/support', 2, 'Y'),
(8, 7, 'FAQ', '/support/faq', 1, 'Y'),
(9, 7, '공지사항', '/support/notice', 2, 'Y');

insert into prefix_menu (m_id, menu_name, url, sort_order, use_yn) values
('0100000000', '상품', '/products', 1, 'Y'),
('0101000000', '의류', '/products/clothes', 1, 'Y'),
('0101010000', '상의', '/products/clothes/top', 1, 'Y'),
('0101020000', '하의', '/products/clothes/bottom', 2, 'Y'),
('0102000000', '전자제품', '/products/electronics', 2, 'Y'),
('0102010000', '노트북', '/products/electronics/laptop', 1, 'Y'),
('0200000000', '고객센터', '/support', 2, 'Y'),
('0201000000', 'FAQ', '/support/faq', 1, 'Y'),
('0202000000', '공지사항', '/support/notice', 2, 'Y');
