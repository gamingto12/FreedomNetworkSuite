/*
 * This file is part of FreedomNetworkSuite - https://github.com/SimplexDevelopment/FreedomNetworkSuite
 * Copyright (C) 2023 Simplex Development and contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package fns.patchwork.command.annotation;

import fns.patchwork.command.Commander;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a public handler method for a {@link Commander}. The first method parameter must be a
 * {@link org.bukkit.command.CommandSender} or {@link org.bukkit.entity.Player}; the remaining parameters must match
 * {@link #args()}.
 * <p>
 * If the final declared argument is a String, it receives the remaining command input joined with spaces. Use
 * {@link #literalIndex()} and {@link #literals()} to constrain a String argument used as a command selector.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Subcommand
{
    /**
     * @return The permission to use when executing this subcommand.
     */
    String permission();

    /**
     * @return The argument types parsed for this handler.
     */
    Class<?>[] args() default {};

    /**
     * The argument index and accepted values for a literal-like string selector.
     * Leave {@link #literalIndex()} at {@code -1} when the argument is free-form.
     */
    int literalIndex() default -1;

    /**
     * Values accepted at {@link #literalIndex()}.
     */
    String[] literals() default {};
}
