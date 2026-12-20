package com.candidates.candidate;

import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A row of the candidates table.
 *
 * There are no mapped relationships to skills, work experience or education. Those are loaded
 * with explicit repository calls, only when needed, so nothing is ever loaded lazily behind the scenes.
 *
 * Times are epoch millis. The version is a plain column: the service compares it with the
 * version the client sent and increments it (see CandidateWriter).
 */
@Entity
@Table(name = "candidates")
public class CandidateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The public id. The numeric id above never leaves the application. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private String uuid;

    private String firstName;
    private String lastName;
    private String email;
    private String mobileNo;
    private String photoKey;
    private String address;
    private String city;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 2)
    private String country;

    /** A read copy of the candidate's skill ids. candidate_skills is the source of truth. */
    @Convert(converter = SkillIdListConverter.class)
    @Column(length = 10000)
    private List<Long> skills = new ArrayList<>();

    private String summary;
    private String currentTitle;
    private String currentCompany;
    private Integer totalExperienceMonths;
    private Integer noticePeriodDays;
    private String status;

    private Long currentCtcAmount;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 3)
    private String currentCtcCurrency;
    private String currentCtcDuration;

    private Long expectedCtcAmount;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 3)
    private String expectedCtcCurrency;
    private String expectedCtcDuration;

    private String linkedinUrl;
    private Long createdTime;
    private Long modifiedTime;
    private Integer version;

    public Long getId() { return id; }

    public String getUuid() { return uuid; }
    public void setUuid(String uuid) { this.uuid = uuid; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getMobileNo() { return mobileNo; }
    public void setMobileNo(String mobileNo) { this.mobileNo = mobileNo; }

    public String getPhotoKey() { return photoKey; }
    public void setPhotoKey(String photoKey) { this.photoKey = photoKey; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }

    public List<Long> getSkills() { return skills; }
    /** Always pass a new list: the column is rewritten only when the list object changes. */
    public void setSkills(List<Long> skills) { this.skills = skills; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getCurrentTitle() { return currentTitle; }
    public void setCurrentTitle(String currentTitle) { this.currentTitle = currentTitle; }

    public String getCurrentCompany() { return currentCompany; }
    public void setCurrentCompany(String currentCompany) { this.currentCompany = currentCompany; }

    public Integer getTotalExperienceMonths() { return totalExperienceMonths; }
    public void setTotalExperienceMonths(Integer totalExperienceMonths) { this.totalExperienceMonths = totalExperienceMonths; }

    public Integer getNoticePeriodDays() { return noticePeriodDays; }
    public void setNoticePeriodDays(Integer noticePeriodDays) { this.noticePeriodDays = noticePeriodDays; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getCurrentCtcAmount() { return currentCtcAmount; }
    public void setCurrentCtcAmount(Long currentCtcAmount) { this.currentCtcAmount = currentCtcAmount; }

    public String getCurrentCtcCurrency() { return currentCtcCurrency; }
    public void setCurrentCtcCurrency(String currentCtcCurrency) { this.currentCtcCurrency = currentCtcCurrency; }

    public String getCurrentCtcDuration() { return currentCtcDuration; }
    public void setCurrentCtcDuration(String currentCtcDuration) { this.currentCtcDuration = currentCtcDuration; }

    public Long getExpectedCtcAmount() { return expectedCtcAmount; }
    public void setExpectedCtcAmount(Long expectedCtcAmount) { this.expectedCtcAmount = expectedCtcAmount; }

    public String getExpectedCtcCurrency() { return expectedCtcCurrency; }
    public void setExpectedCtcCurrency(String expectedCtcCurrency) { this.expectedCtcCurrency = expectedCtcCurrency; }

    public String getExpectedCtcDuration() { return expectedCtcDuration; }
    public void setExpectedCtcDuration(String expectedCtcDuration) { this.expectedCtcDuration = expectedCtcDuration; }

    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }

    public Long getCreatedTime() { return createdTime; }
    public void setCreatedTime(Long createdTime) { this.createdTime = createdTime; }

    public Long getModifiedTime() { return modifiedTime; }
    public void setModifiedTime(Long modifiedTime) { this.modifiedTime = modifiedTime; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    /** Marks the candidate as modified now. Called for every change, including changes to its entries. */
    public void touch(long now) {
        this.modifiedTime = now;
        this.version = this.version + 1;
    }
}
