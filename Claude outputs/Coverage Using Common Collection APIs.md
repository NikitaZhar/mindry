# Отчёт покрытия: Using Common Collection APIs

- Утверждений: 51 — главное 24, деталь 25, справка 2.
- Непокрытых: 0, кроме 2 исключённых справок.
- Вопросов: 47, в среднем 1,6 утверждения на вопрос (цель правил — 2–2,5).
- Каждое главное утверждение — не меньше чем в двух вопросах.

## По подразделам

| Подраздел | Утверждений | Вопросов |
|---|---|---|
| Using Common Collection APIs | 10 | 7 |
| Understanding Generic Types | 5 | 6 |
| Applying the Diamond Operator | 3 | 3 |
| Applying var | 2 | 3 |
| Adding Data | 4 | 4 |
| Removing Data | 3 | 2 |
| Counting Elements | 3 | 2 |
| Clearing the Collection | 3 | 2 |
| Checking Contents | 2 | 2 |
| Removing with Conditions | 4 | 4 |
| Iterating on a Collection | 6 | 6 |
| Determining Equality | 6 | 6 |

## Перечень утверждений

| № | Вес | Вид | Утверждение | Вопросы |
|---|---|---|---|---|
| 0-01 | деталь | определение | Java Collections Framework — набор классов java.util для хранения коллекций; коллекция — группа объектов в одном объекте | 1 |
| 0-02 | деталь | определение | List — упорядочен, допускает повторы, доступ по индексу (подробно — раздел Using the List Interface) | 2 |
| 0-03 | деталь | определение | Set — без повторов (подробно — Using the Set Interface) | 3 |
| 0-04 | деталь | определение | Queue — элементы в определённом порядке обработки (подробно — Using the Queue and Deque Interfaces) | 4 |
| 0-05 | деталь | определение | Deque — подинтерфейс Queue, доступ с обоих концов | 4 |
| 0-06 | деталь | определение | Map — ключ и значение, ключи не повторяются (подробно — Using the Map Interface) | 3 |
| 0-07 | главное | различие | Map входит в Framework, но не реализует Collection | 5, 6 |
| 0-08 | деталь | причина | Причина: парам ключ–значение нужны другие методы | 6 |
| 0-09 | справка | свойство | В Java 21 появились sequenced-коллекции | не спрашивается: введение лишь отсылает к разделу Introducing Sequenced Collections — вопросы будут там |
| 0-10 | деталь | определение | Convenience methods: то же можно написать иначе, но код проще писать и читать | 7 |
| 1-01 | главное | определение | Generics — параметризованный тип: List<Integer>, Set<String> | 8, 9 |
| 1-02 | главное | свойство | Без generics при чтении элемента нужно приведение типа; с generics — нет | 10, 12 |
| 1-03 | деталь | свойство | Без generics в список можно добавить объект постороннего типа | 10 |
| 1-04 | главное | правило | С generics добавление постороннего типа — ошибка компиляции | 11, 12 |
| 1-05 | деталь | свойство | Типом может быть собственный класс; код коллекций от типа не меняется | 13 |
| 2-01 | главное | определение | <> позволяет не писать тип справа, если он выводится | 14, 15 |
| 2-02 | главное | ограничение | <> нельзя использовать как тип в объявлении переменной и параметра | 14, 16 |
| 2-03 | деталь | свойство | Для компилятора запись с <> и полная запись равносильны, и для вложенных типов | 15 |
| 2-04 | главное | различие | var выводит тип из правой части, <> — из левой | 17, 18 |
| 2-05 | главное | правило | var вместе с <> компилируется, тип — Object | 18, 19 |
| 3-01 | деталь | свойство | add() возвращает, удалось ли добавить элемент | 22 |
| 3-02 | главное | свойство | List допускает повторы — add() возвращает true каждый раз | 21, 22 |
| 3-03 | главное | свойство | Set повторов не допускает — add() повтора возвращает false | 20, 21 |
| 3-04 | деталь | определение | E — тип, с которым создана коллекция | 23 |
| 4-01 | главное | правило | remove() удаляет только одно совпадение | 24, 25 |
| 4-02 | деталь | свойство | remove() возвращает, было ли удалено совпадение | 25 |
| 4-03 | справка | свойство | Параметр remove() — Object | не спрашивается: видно из сигнатуры, источник на этом не останавливается |
| 5-01 | главное | свойство | size() — число элементов, повторы считаются | 26, 27 |
| 5-02 | деталь | свойство | isEmpty() — true, когда элементов нет | 26 |
| 5-03 | деталь | различие | Размер новой коллекции — 0, хотя ёмкость больше 0 | 27 |
| 6-01 | главное | свойство | clear() удаляет все элементы | 28, 29 |
| 6-02 | деталь | причина и следствие | После clear() — пустой ArrayList размера 0 | 28 |
| 6-03 | деталь | свойство | clear() ничего не возвращает | 29 |
| 7-01 | деталь | свойство | contains() проверяет, есть ли значение в коллекции | 31 |
| 7-02 | главное | правило | contains() вызывает equals() элементов | 30, 31 |
| 8-01 | главное | свойство | removeIf() удаляет все элементы, подходящие под условие | 32, 34 |
| 8-02 | главное | свойство | Параметр — Predicate: один параметр, возвращает boolean | 33, 34 |
| 8-03 | деталь | свойство | Условие — лямбда или ссылка на метод | 35 |
| 8-04 | деталь | свойство | String::isEmpty равносильно s -> s.isEmpty() | 35 |
| 9-01 | деталь | свойство | forEach() вместо цикла | 36, 38 |
| 9-02 | главное | свойство | Параметр forEach() — Consumer: один параметр, ничего не возвращает | 37, 38 |
| 9-03 | деталь | свойство | Действие — ссылка на метод или лямбда | 36 |
| 9-04 | деталь | свойство | Другой способ — расширенный for (повтор главы 3) | 39 |
| 9-05 | главное | различие | hasNext() проверяет, есть ли следующее значение (выполнится ли next() без исключения) | 40, 41 |
| 9-06 | главное | различие | next() переходит к следующему элементу | 40, 41 |
| 10-01 | главное | свойство | equals() сравнивает тип и содержимое | 43, 45 |
| 10-02 | главное | свойство | List при сравнении учитывает порядок | 42, 44 |
| 10-03 | главное | свойство | Set при сравнении порядок не учитывает | 42, 44 |
| 10-04 | деталь | правило | List и Set с теми же значениями не равны: типы разные | 42, 45 |
| 10-05 | главное | свойство | null можно добавить в ArrayList<Integer> | 46, 47 |
| 10-06 | главное | правило | Распаковка null в int — NullPointerException | 46, 47 |

## Вопросы

1. Which description matches the Java Collections Framework?
2. An application keeps visit dates in arrival order, preserves repeated dates, and reads the third date by its position. Which interface fits?
3. Which statements about duplicates are correct? (Choose Two)
4. How are Queue and Deque related?
5. Which statement describes the place of Map in the Java Collections Framework?
6. Why are maps treated differently from lists, sets, and queues and kept apart from Collection?
7. What makes a method of the Collections API a convenience method?
8. What does the term generics mean in Java?
9. What does the type Set<String> express?
10. A list is declared as List numbers = new ArrayList(List.of(1,2,3)); without generics. What follows? (Choose Two)
11. The variable numbers is declared as List<Integer>. What is the result of writing numbers.add("Welcome to the zoo!");?
12. What do you gain by changing List to List<Integer>? (Choose Two)
13. You wrote a class Visitor. What is enough to get a typed list of its objects?
14. Which declaration uses the diamond operator correctly?
15. How does the compiler treat Map<Long,List<Integer>> map = new HashMap<>();?
16. Why does the method declaration void use(List<> data) {} fail to compile?
17. From which side of a declaration do var and the diamond operator infer the generic type?
18. You want to use var and still get a list of Integer values. Which declaration is right?
19. What is the result of the line var map = new HashMap<>();?
20. animals is an empty HashSet<String>. What do two consecutive calls animals.add("Sparrow") return?
21. The value "Sparrow" is added twice to an empty collection. Which results are correct? (Choose Two)
22. A program checks the result of add() on an ArrayList to detect repeated values. Why does this check fail?
23. In the signature boolean add(E element), what does E stand for?
24. birds is an ArrayList with the contents [hawk, hawk]. What does it contain after birds.remove("hawk")?
25. Which statements about the call remove(object) on a Collection are correct? (Choose Two)
26. "hawk" is added twice to a new ArrayList named birds. What do birds.isEmpty() and birds.size() return?
27. How do size and capacity compare right after new ArrayList<>() according to the chapter?
28. birds is an ArrayList with two elements. What is true after birds.clear()? (Choose Two)
29. Which method discards all elements of a collection whatever their values and returns nothing?
30. How does contains() on an ArrayList decide that an element matches?
31. visitors is an ArrayList<Visitor>. visitors.contains(v) returns false, although the list holds a visitor with the same data as v. Which method of Visitor do you check first?
32. names contains [Ann, Bob, Ann, Cid]. Which single call removes both "Ann" elements?
33. Which functional interface describes the parameter of removeIf(), and why?
34. list contains [Magician, Assistant]. What does it contain after list.removeIf(s -> s.startsWith("A"))?
35. Which lambda can replace the method reference in set.removeIf(String::isEmpty)?
36. cats is a Collection<String>. Which calls print every name without a loop? (Choose Two)
37. What does the Consumer passed to forEach() do for each element?
38. You already have a Predicate<String> variable named test. Why is cats.forEach(test) rejected by the compiler?
39. coll is a Collection<String>. Which loop header is a correct enhanced for loop?
40. How do the Iterator methods hasNext() and next() differ?
41. A list has two elements. Code calls next() on its iterator three times and never calls hasNext(). What happens on the third call?
42. Which comparisons return true? (Choose Two)
43. What does the implementation of equals() in collections compare?
44. Two groups of ticket numbers count as equal when they hold the same numbers in any order. Which collection gives this result from equals(), and why?
45. List.of(1, 2).equals(Set.of(1, 2)) returns false. What is the reason?
46. heights is an empty ArrayList<Integer>. The code runs heights.add(null); and then int h = heights.get(0); Which part throws a NullPointerException?
47. Which statements about null and an ArrayList<Integer> are correct? (Choose Two)
