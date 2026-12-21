package com.rahul.jodaan.model;

public class MaskedPaymentMethod {
    private int id;
    private int userId;
    private String methodType; // UPI, CARD, NETBANKING
    private String maskedLabel;
    private String providerHint;
    private boolean defaultMethod;
    private String createdAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public String getMethodType() { return methodType; }
    public void setMethodType(String methodType) { this.methodType = methodType; }
    public String getMaskedLabel() { return maskedLabel; }
    public void setMaskedLabel(String maskedLabel) { this.maskedLabel = maskedLabel; }
    public String getProviderHint() { return providerHint; }
    public void setProviderHint(String providerHint) { this.providerHint = providerHint; }
    public boolean isDefaultMethod() { return defaultMethod; }
    public void setDefaultMethod(boolean defaultMethod) { this.defaultMethod = defaultMethod; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
