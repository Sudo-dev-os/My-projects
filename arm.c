#include <stdio.h>
#include <math.h>

int main() 
{
    int number;
    printf("Enter a number: ");
    scanf("%d", &number);

    int original = number;
    int digitCount = 0;

    int n = number;
    while (n > 0) {
        digitCount++;
        n /= 10;
    }

    if (digitCount == 0) {
        digitCount = 1;
    }

    int total = 0;

    n = number;
    while (n > 0) {
        int currentDigit = n % 10;
        total += (int)pow(currentDigit, digitCount);

        n /= 10;
    }

    if (total == original) {
        printf("%d is an Armstrong number.\n", original);
    } else {
        printf("%d is not an Armstrong number.\n", original);
    }

    return 0;
}
