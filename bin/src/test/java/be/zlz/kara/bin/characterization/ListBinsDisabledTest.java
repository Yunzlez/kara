package be.zlz.kara.bin.characterization;

import org.junit.jupiter.api.Test;

/** With the default settings the API must not give away the names of other people's bins. */
class ListBinsDisabledTest extends CharacterizationBase {

    @Test
    void binsAreNotListedByDefault() throws Exception {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("list bins", "GET", "/api/v1/bins");
        t.call("list bins, trailing slash", "GET", "/api/v1/bins/");
        t.call("list bins, paged", "GET", "/api/v1/bins?page=0&limit=1");
        t.call("creating a bin still works", "POST", "/api/v1/bins");
        t.call("a known bin can still be read", "GET", "/api/v1/bins/" + bin + "/logs");
        Golden.check("list-bins-disabled", t.text());
    }
}
