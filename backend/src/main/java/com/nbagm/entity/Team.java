package com.nbagm.entity;

import jakarta.persistence.*;

@Entity
public class Team {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Conference conference;

    @Column(nullable = false, unique = true, length = 3)
    private String abbreviation;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "logo_file_id")
    private StoredFile logoFile;
    private Boolean logoImportDisabled;

    protected Team() {
    }

    public Team(String name, Conference conference, String abbreviation) {
        this.name = name;
        this.conference = conference;
        this.abbreviation = abbreviation;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public Conference getConference() { return conference; }
    public String getAbbreviation() { return abbreviation; }
    public StoredFile getLogoFile() { return logoFile; }

    public void changeLogo(StoredFile logoFile) {
        this.logoFile = logoFile;
    }

    public void removeLogo() {
        logoFile = null;
        logoImportDisabled = true;
    }

    public boolean isLogoImportDisabled() {
        return Boolean.TRUE.equals(logoImportDisabled);
    }
}
