// expect: T203 at 5:5
package reject;

Result<Unit, String> log(String message) {
    System.out.println(message);
    return Ok();
}
