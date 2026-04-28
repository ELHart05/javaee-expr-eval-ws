package com.hissab.entities;

import javax.persistence.*;
import java.util.logging.Logger;
import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "calcul_trace")
@NamedQueries({
    @NamedQuery(
        name = "CalculTrace.findAll",
        query = "SELECT c FROM CalculTrace c ORDER BY c.dateCalcul DESC"
    ),
    @NamedQuery(
        name = "CalculTrace.count",
        query = "SELECT COUNT(c) FROM CalculTrace c"
    ),
    @NamedQuery(
        name = "CalculTrace.findByTypeInput",
        query = "SELECT c FROM CalculTrace c WHERE c.typeInput = :typeInput ORDER BY c.dateCalcul DESC"
    )
})
public class CalculTrace implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(CalculTrace.class.getName());
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    
    @Column(name = "expression", nullable = false, length = 500)
    private String expression;
    
    @Column(name = "resultat", nullable = false)
    private Double resultat;
    
    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "date_calcul", nullable = false)
    private Date dateCalcul;
    
    @Column(name = "type_input", length = 20)
    private String typeInput;
    
    @Column(name = "duree_ms")
    private Long dureeMs;
    
    @Version
    @Column(name = "version")
    private Long version;
    
    // constructeurs
    public CalculTrace() {
        this.dateCalcul = new Date();
    }
    
    public CalculTrace(String expression, Double resultat, String typeInput, Long dureeMs) {
        this();
        this.expression = expression;
        this.resultat = resultat;
        this.typeInput = typeInput;
        this.dureeMs = dureeMs;
    }
    
    //ensure date is set
    @PrePersist
    protected void onCreate() {
        if (dateCalcul == null) {
            dateCalcul = new Date();
        }
    }
    
    // setters & getters
    public Long getId() { 
        return id; 
    }
    
    public void setId(Long id) { 
        this.id = id; 
    }
    
    public String getExpression() { 
        return expression; 
    }
    
    public void setExpression(String expression) { 
        this.expression = expression; 
    }
    
    public Double getResultat() { 
        return resultat; 
    }
    
    public void setResultat(Double resultat) { 
        this.resultat = resultat; 
    }
    
    public Date getDateCalcul() { 
        return dateCalcul; 
    }
    
    public void setDateCalcul(Date dateCalcul) { 
        this.dateCalcul = dateCalcul; 
    }
    
    public String getTypeInput() { 
        return typeInput; 
    }
    
    public void setTypeInput(String typeInput) { 
        this.typeInput = typeInput; 
    }
    
    public Long getDureeMs() { 
        return dureeMs; 
    }
    
    public void setDureeMs(Long dureeMs) { 
        this.dureeMs = dureeMs; 
    }
    
    public Long getVersion() {
        return version;
    }
    
    public void setVersion(Long version) {
        this.version = version;
    }
    
    @Override
    public String toString() {
        return "CalculTrace{" +
                "id=" + id +
                ", expression='" + expression + '\'' +
                ", resultat=" + resultat +
                ", dateCalcul=" + dateCalcul +
                ", typeInput='" + typeInput + '\'' +
                ", dureeMs=" + dureeMs +
                ", version=" + version +
                '}';
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CalculTrace)) return false;
        CalculTrace that = (CalculTrace) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}