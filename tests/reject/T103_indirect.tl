// expect: T103 at 4:8
package reject;

record Department(String name, List<Employee> staff) {}

record Employee(String name, Department department) {}
