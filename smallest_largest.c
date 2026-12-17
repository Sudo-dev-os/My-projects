#include <stdio.h>

int main()
{
    int a, b, c;
    int smallest, largest;
    printf("Enter three numbers a, b, c: ");
    scanf("%d,%d,%d", &a, &b, &c);

    smallest = a;
    if (b < smallest)
        smallest = b;
    if (c < smallest)
        smallest = c;

    largest = a;
    if (b > largest)
        largest = b;
    if (c > largest)
        largest = c;

    printf("Smallest: %d\nLargest: %d\n", smallest, largest);
    return 0;
}
