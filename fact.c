#include <stdio.h>

int main() {
    int n;
    int factorial = 1;

    printf("Enter a number: ");
    scanf("%d", &n);

    /*
    if (n < 0) {
        printf("Please enter a non-negative integer.\n");
        return 1;
    }
    */

    for (int i = 2; i <= n; i++) {
        factorial = factorial * i;
    }

    printf("Factorial of %d is : %d\n", n, factorial);
    return 0;
}
