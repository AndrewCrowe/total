// expect: T208 at 4:5
package reject;

int describe(Option<int> x) {
    switch (x) {
        case Some(val v) -> {
            return v;
        }
        case None -> {
        }
    }
}
