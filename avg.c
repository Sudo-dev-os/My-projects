#include <stdio.h>

int main(void) {
    int n, i;
    float number, sum = 0.0;

    printf("Enter the number of values: ");
    scanf("%d", &n);

    for (i = 0; i < n; i++)
    {
        printf("Enter number %d: ", i + 1);
        scanf("%f", &number);
        sum += number;
    }

    printf("Average: %0.2f\n", sum / n);
    return 0;
}
