package group.model;

public class Librarian {

    private int userId;
    private String userName;
    private String email;
    private String phone;
    private String role;

    public Librarian(int userId, String userName, String email, String phone, String role) {
        this.userId = userId;
        this.userName = userName;
        this.email = email;
        this.phone = phone;
        this.role = role;
    }

    public int getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getRole() {
        return role;
    }
}
