-- Пререквизит источника (V3, флажок «Пререквизит для источника») и требования модуля MS Learn (V2, список
-- Prerequisites со страницы модуля) убраны из приложения (решение владельца 13.12.2026, стенограмма §191): разделы,
-- отмеченные пререквизитом, стоят в общем оглавлении по своему порядку (ord).
alter table lib_section drop column prerequisite;
alter table lib_section drop column prerequisites;
