package model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "hall")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Hall {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_hall")
    private int idHall;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "dome_diameter", nullable = false)
    private double domeDiameter;

    @Column(name = "surface_type", nullable = false, length = 50)
    private String surfaceType;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "address", nullable = false, length = 255)
    private String address;

}