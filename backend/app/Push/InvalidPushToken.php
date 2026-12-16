<?php

namespace App\Push;

use RuntimeException;

/** The phone's push token is no longer valid: forget it. */
class InvalidPushToken extends RuntimeException {}
