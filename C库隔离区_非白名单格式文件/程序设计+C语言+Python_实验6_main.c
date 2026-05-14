#include <stdio.h>
#include <string.h>
#include <malloc.h>
struct node
{
    int data;
};
// 错误写法
/*
void addnode(struct node* n1)
{
    n1 = (struct node*)malloc(sizeof(struct node));
    n1->data = 9;
}*/
// 正确写法

void addnode(struct node** n1)
{
    *n1 = (struct node*)malloc(sizeof(struct node));
    (*n1)->data = 9;
}
int main()
{
    struct node* n1 = NULL;
    // 指针的值传递
    // addnode(n1);
    // 传递指针的地址
    addnode(&n1);
    printf("%d", n1->data);
    return 0;
}
