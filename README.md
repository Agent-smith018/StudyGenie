# StudyGenie 📚

**Learn. Teach. Grow.**

StudyGenie is an Android-based educational platform that connects Students and Teachers in one application. Teachers can create and manage courses, while Students can browse courses, add them to their cart, purchase courses, and access learning materials.

The application provides separate interfaces for Students and Teachers, real-time database integration, secure payment processing, and AI-assisted learning features.

---

## ✨ Features

### 👨‍🎓 Student Features
- Student registration and login.
- Browse available courses.
- View course details, descriptions, categories, levels, and prices.
- Add courses to the shopping cart.
- Manage cart items and view totals.
- Select a preferred currency.
- Purchase courses through Stripe.
- View order history and payment status.
- Manage personal profile information.
- Access purchased course learning topics.
- AI-assisted study and quiz features.

### 👨‍🏫 Teacher Features
- Teacher registration and login.
- Dedicated Teacher Dashboard.
- Create new courses.
- View and manage created courses.
- Edit existing courses.
- Delete courses.
- View sales transactions.
- Track total earnings.
- View student and course purchase information.
- Manage teacher profile information.

### 🔐 Authentication and Security
- Firebase Authentication for user registration and login.
- Role-based navigation for Students and Teachers.
- Firebase Realtime Database for application data.
- User-specific profile access.
- Teacher course ownership permissions.
- Protected order, enrollment, and sales records.
- Backend verification of Stripe payments.

### 💳 Payment Integration
- Stripe PaymentSheet integration.
- Backend PaymentIntent creation.
- Payment verification before order creation.
- Orders and enrollments saved after successful payment.
- Teacher sales records generated after purchases.
- Currency conversion using the Frankfurter API.

---

## 🛠️ Technologies Used

| Category | Technologies |
|---|---|
| Programming Language | Java |
| UI Development | XML |
| Platform | Android |
| IDE | Android Studio |
| Authentication | Firebase Authentication |
| Database | Firebase Realtime Database |
| Backend | Node.js, Express.js |
| Payment Gateway | Stripe |
| Currency API | Frankfurter API |
| AI Learning | AI-assisted study and quiz features |
| Version Control | Git and GitHub |
| Minimum Android SDK | 24 |

---

## 🏗️ System Architecture

StudyGenie uses an Android frontend connected to Firebase and a Node.js backend.

```text
              StudyGenie Android App
                       |
             Firebase Authentication
                       |
              Role-Based Navigation
                  /         \
             Student       Teacher
                |              |
          Browse Courses   Manage Courses
          Shopping Cart    Teacher Sales
          Orders           Teacher Profile
          Study Features
                |
          Firebase Realtime
               Database
                |
          Node.js / Express
               Backend
                |
             Stripe API
                |
         Payment Verification
                |
          Firebase Admin SDK
                |
        Orders / Enrollments /
           Teacher Sales
```

---

## 📂 Project Structure

```text
StudyGenie/
│
├── app/
│   └── src/
│       └── main/
│           ├── java/com/example/studygenie/
│           │
│           │   ├── LoginActivity.java
│           │   ├── RegisterActivity.java
│           │   ├── SplashActivity.java
│           │   ├── RoleRouter.java
│           │
│           │   ├── StudentHomeActivity.java
│           │   ├── BrowseFragment.java
│           │   ├── CartFragment.java
│           │   ├── OrdersFragment.java
│           │   ├── StudentProfileFragment.java
│           │
│           │   ├── TeacherDashboardActivity.java
│           │   ├── MyCoursesFragment.java
│           │   ├── SalesFragment.java
│           │   ├── TeacherProfileFragment.java
│           │   ├── CreateCourseActivity.java
│           │
│           │   ├── CourseDetailsActivity.java
│           │   ├── Checkout.java
│           │   ├── AiStudyActivity.java
│           │   └── StudyTopicsActivity.java
│           │
│           └── res/
│               ├── layout/
│               ├── drawable/
│               ├── mipmap/
│               └── values/
│
├── studygenie-backend/
│   ├── server.js
│   ├── package.json
│   └── .env
│
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

*The structure above highlights the main application components; additional model, adapter, utility, and resource files are omitted for readability.*

---

## ⚙️ Installation and Setup

### 1. Clone the Repository

```bash
git clone https://github.com/Agent-smith018/StudyGenie.git

cd StudyGenie
```

### 2. Open the Android Project

1. Open Android Studio.
2. Select **Open Project**.
3. Choose the cloned `StudyGenie` directory.
4. Allow Gradle to synchronize.
5. Configure an Android emulator or physical device.

### 3. Configure Firebase

1. Create a Firebase project.
2. Register the Android application using its package name:

```text
com.example.studygenie
```

3. Enable Firebase Authentication.
4. Configure Email/Password authentication.
5. Create a Firebase Realtime Database.
6. Download `google-services.json`.
7. Place it inside the Android `app/` directory.
8. Configure the database security rules.

### 4. Configure the Backend

Navigate to the backend directory:

```bash
cd studygenie-backend
```

Install dependencies:

```bash
npm install
```

Configure the required environment variables and Firebase Admin SDK credentials according to the backend configuration.

**Important:** Never commit Stripe secret keys, Firebase service-account credentials, or other private environment variables to GitHub.

Start the backend using the start script defined in `package.json`:

```bash
npm start
```

The backend is configured to use port `4242`.

### 5. Connect the Android Emulator to the Backend

For an Android emulator running on the same development machine:

```bash
adb reverse tcp:4242 tcp:4242
```

This allows the emulator to access the backend running on the development computer.

### 6. Build and Run

From the project root:

```bash
./gradlew assembleDebug
```

If the build succeeds, run the application using Android Studio.

---

## 🗄️ Firebase Database Structure

StudyGenie uses Firebase Realtime Database.

The main database paths include:

```text
StudyGenie
│
├── users/
│   └── {uid}/
│       ├── name
│       ├── email
│       ├── role
│       └── phone
│
├── courses/
│   └── {courseId}/
│       ├── teacherId
│       ├── teacherName
│       ├── title
│       ├── description
│       ├── category
│       ├── level
│       ├── priceCad
│       ├── contentUrl
│       └── createdAt
│
├── carts/
│   └── {studentUid}/
│       └── {courseId}/
│
├── orders/
│   └── {studentUid}/
│       └── {orderId}/
│
├── enrollments/
│   └── {studentUid}/
│       └── {courseId}/
│
├── teacherSales/
│   └── {teacherUid}/
│       └── {orderId}/
│
├── studyTopics/
│
├── quizHistory/
│
└── quizUsage/
```

---

## 💰 Payment Workflow

1. A Student selects a course.
2. The course is added to the Student's cart.
3. The backend retrieves the original course prices from Firebase.
4. The backend creates a Stripe PaymentIntent.
5. The Student completes payment through Stripe PaymentSheet.
6. The backend verifies the payment with Stripe.
7. A paid order is saved in Firebase.
8. Enrollment records are created.
9. Teacher sales records are generated.
10. The Student can access purchased learning content.

The backend uses Firebase Admin SDK for trusted database operations.

---

## 🌿 Git Workflow

The project uses Git branches to organize development work.

Example:

```bash
git checkout -b feature-name

git add .

git commit -m "Describe your changes"

git push -u origin feature-name
```

Pull requests are used to review and merge completed user stories.

---

## 👥 Contributors

- **Smit Prajapati** — Android development, Student and Teacher features, UI implementation, payment workflow, and Firebase integration.
- **Krunal** — Android development, application features, and collaborative project development.

---

## 🎯 Project Objective

The main objective of StudyGenie is to provide an accessible educational platform where Teachers can share their knowledge through courses and Students can discover, purchase, and learn from those courses.

The project demonstrates practical implementation of Android development, Firebase integration, REST APIs, payment processing, authentication, database security, and collaborative software development.

---

**Repository:** https://github.com/Agent-smith018/StudyGenie

**Project:** StudyGenie — Learn. Teach. Grow.
