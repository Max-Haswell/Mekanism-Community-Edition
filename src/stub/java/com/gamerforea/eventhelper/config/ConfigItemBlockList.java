package com.gamerforea.eventhelper.config;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Заглушка для клиентской сборки: настоящий EventHelper не требуется. */
@Retention(RetentionPolicy.RUNTIME)
public @interface ConfigItemBlockList
{
	String name() default "";

	String category() default "";

	String comment() default "";

	String oldName() default "";

	String oldCategory() default "";
}
