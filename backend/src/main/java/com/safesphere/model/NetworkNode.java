package com.safesphere.model;

import jakarta.persistence.*;

@Entity
@Table(name = "network_nodes")
public class NetworkNode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 16)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 60)
    private String nodeType;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    private int posX;
    private int posY;

    public NetworkNode() {}

    public NetworkNode(String code, String name, String nodeType, String status, int posX, int posY) {
        this.code = code;
        this.name = name;
        this.nodeType = nodeType;
        this.status = status;
        this.posX = posX;
        this.posY = posY;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getNodeType() { return nodeType; }
    public void setNodeType(String nodeType) { this.nodeType = nodeType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getPosX() { return posX; }
    public void setPosX(int posX) { this.posX = posX; }

    public int getPosY() { return posY; }
    public void setPosY(int posY) { this.posY = posY; }
}
