package be.zlz.kara.bin.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import java.util.HashMap;
import java.util.Map;

@Entity
public class RequestMetric {

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Id
    private long id;

    @OneToOne
    @JoinColumn(name = "bin_id", foreignKey = @ForeignKey(name = "FK1m4gb0ajjg5vqsw68yrgkro2n"))
    private Bin bin;

    // Bin and RequestMetric reference each other eagerly; Hibernate 7 joins this collection twice in that graph and then
    // keeps only the first entry, so load it with its own select.
    @Fetch(FetchMode.SELECT)
    @ElementCollection(targetClass = Integer.class, fetch = FetchType.EAGER)
    @MapKeyClass(String.class)
    @CollectionTable(name = "request_metric_counts", joinColumns = @JoinColumn(name = "request_metric_id", foreignKey = @ForeignKey(name = "FK8cw8ffr54eqe5ikkp0li2y7py")))
    private Map<String, Integer> counts;

    public RequestMetric(){
        this.counts = new HashMap<>();
    }

    public RequestMetric(Bin bin) {
        this.bin = bin;
        this.counts = new HashMap<>();
    }

    public long getId() {
        return id;
    }

    public Bin getBin() {
        return bin;
    }

    public void setBin(Bin bin) {
        this.bin = bin;
    }

    public Map<String, Integer> getCounts() {
        return counts;
    }
}
