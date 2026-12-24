package mchorse.mclib.config.values;

public final class ConfigRegression
{
    private static int passed;
    private static int failed;

    private static void check(String name, boolean condition)
    {
        if (condition)
        {
            passed++;
            System.out.println("PASS: " + name);
        }
        else
        {
            failed++;
            System.err.println("FAIL: " + name);
        }
    }

    public static void main(String[] args)
    {
        testBoolean();
        testFloat();
        testDouble();

        System.out.println();
        System.out.println("Passed: " + passed);
        System.out.println("Failed: " + failed);

        if (failed != 0)
        {
            throw new AssertionError("Configuration regression failed");
        }
    }

    private static void testBoolean()
    {
        ValueBoolean value = new ValueBoolean("boolean", false);

        check("MC-001: true",
            value.parseFromCommand("true") && value.get());

        check("MC-001: false",
            value.parseFromCommand("false") && !value.get());

        check("MC-001: numeric true",
            value.parseFromCommand("1") && value.get());

        check("MC-001: numeric false",
            value.parseFromCommand("0") && !value.get());

        String[] invalid = {"abc", "", "2", "-1", "yes", "no"};

        for (String input : invalid)
        {
            value.set(true);

            check("MC-001: reject [" + input + "]",
                !value.parseFromCommand(input) && value.get());

            value.set(false);

            check("MC-001: preserve false [" + input + "]",
                !value.parseFromCommand(input) && !value.get());
        }
    }

    private static void testFloat()
    {
        ValueFloat value = new ValueFloat("float", 0.5F, 0F, 1F);

        check("MC-003: valid float",
            value.parseFromCommand("0.75") && value.get() == 0.75F);

        check("MC-003: lower boundary",
            value.parseFromCommand("0") && value.get() == 0F);

        check("MC-003: upper boundary",
            value.parseFromCommand("1") && value.get() == 1F);

        String[] invalid = {
            "abc", "", "NaN", "Infinity", "-Infinity",
            "-0.1", "1.1", "1e100"
        };

        for (String input : invalid)
        {
            value.set(0.5F);

            check("MC-003: reject [" + input + "]",
                !value.parseFromCommand(input) && value.get() == 0.5F);
        }
    }

    private static void testDouble()
    {
        ValueDouble value = new ValueDouble("double", 0.5D, 0D, 1D);

        check("MC-002: valid double",
            value.parseFromCommand("0.75") && value.get() == 0.75D);

        check("MC-002: lower boundary",
            value.parseFromCommand("0") && value.get() == 0D);

        check("MC-002: upper boundary",
            value.parseFromCommand("1") && value.get() == 1D);

        String[] invalid = {
            "abc", "", "NaN", "Infinity", "-Infinity",
            "-0.1", "1.1", "1e400"
        };

        for (String input : invalid)
        {
            value.set(0.5D);

            check("MC-002: reject [" + input + "]",
                !value.parseFromCommand(input) && value.get() == 0.5D);
        }
    }
}
