package group.model;

public class Member {

    private int memberId;
    private String memberName;
    private String phone;
    private String email;
    private String address;
    private String registrationDate;

    public Member(int memberId, String memberName, String phone, String email, String address, String registrationDate) {
        this.memberId = memberId;
        this.memberName = memberName;
        this.phone = phone;
        this.email = email;
        this.address = address;
        this.registrationDate = registrationDate;
    }

    public int getMemberId() {
        return memberId;
    }

    public String getMemberName() {
        return memberName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getAddress() {
        return address;
    }

    public String getRegistrationDate() {
        return registrationDate;
    }
}
