
#include <stdio.h>

typedef struct date
{
    int year;
    int month;
    int day;
} DATE;

typedef struct student
{
    long studentID;
    char studentName[10];
    char studentSex;
    DATE birthday;       // ← 结构体类型成员（不是指针）
    int score[4];
} STUDENT;

int main()
{
    STUDENT stu1;

    stu1.studentID = 100310121;

    // 访问嵌套结构体成员 → 用 .
    stu1.birthday.year  = 1991;
    stu1.birthday.month = 5;
    stu1.birthday.day   = 19;

    printf("Birthday: %d-%02d-%02d\n",
           stu1.birthday.year,
           stu1.birthday.month,
           stu1.birthday.day);
    return 0;
}
