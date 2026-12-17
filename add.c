#include <stdio.h>

int main(void) {
    int n, i, number;
    int sum = 0;

    printf("Enter the number of values: ");
    scanf("%d", &n);

    for (i = 0; i < n; i++) {
        printf("Enter number %d: ", i + 1);
        scanf("%d", &number);
        sum += number;
    }

    printf("Sum = %d\n", sum);
    return 0;
}
