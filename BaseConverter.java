package charmy;

public class BaseConverter {

    // Convert any base to decimal
    public long convertToDecimal(
            String number,
            int base
    ) {

        return Long.parseLong(number, base);
    }

    // Convert decimal to any base
    public String convertFromDecimal(
            long number,
            int base
    ) {

        return Long.toString(number, base)
                .toUpperCase();
    }

    // Arithmetic Operations
    public String performArithmetic(
            String n1,
            String n2,
            int b1,
            int b2,
            String operation,
            int outputBase
    ) {

        long num1 =
                convertToDecimal(n1, b1);

        long num2 =
                convertToDecimal(n2, b2);

        long result = 0;

        switch (operation) {

            case "+":
                result = num1 + num2;
                break;

            case "-":
                result = num1 - num2;
                break;

            case "*":
                result = num1 * num2;
                break;

            case "/":

                if (num2 == 0) {

                    throw new ArithmeticException(
                            "Division by zero"
                    );
                }

                result = num1 / num2;
                break;

            default:

                throw new IllegalArgumentException(
                        "Invalid operation"
                );
        }

        return convertFromDecimal(
                result,
                outputBase
        );
    }
}